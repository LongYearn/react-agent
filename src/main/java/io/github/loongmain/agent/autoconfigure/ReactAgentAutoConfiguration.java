package io.github.loongmain.agent.autoconfigure;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.model.transport.HttpTransport;
import io.agentscope.core.model.transport.HttpTransportFactory;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.config.ReactAgentToolkitCustomizer;
import io.github.loongmain.agent.factory.ReactAgentFactory;
import io.github.loongmain.agent.manager.DefaultReactAgentManager;
import io.github.loongmain.agent.manager.ReactAgentManager;
import io.github.loongmain.agent.memory.ReactAgentStateStoreFactory;
import io.github.loongmain.agent.service.DefaultReactAgentService;
import io.github.loongmain.agent.service.ReactAgentService;
import io.github.loongmain.agent.subagent.DynamicSubagentRegistry;
import io.github.loongmain.agent.tool.AmapTool;
import io.github.loongmain.agent.tool.WeatherTool;
import io.github.loongmain.agent.tool.WebSearchTool;
import io.github.loongmain.modelrouter.chat.ChatModelRouter;
import io.github.loongmain.modelrouter.chat.ChatModelRouterAutoConfiguration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * React Agent 自动配置。
 *
 * <p>读取 {@code loongmain.agent.agents} 中的每个 agent 配置，分别创建独立的 ReActAgent、
 * Toolkit 和 AgentStateStore，并通过 {@link ReactAgentManager} 按 agent key 获取。
 */
@AutoConfiguration(after = ChatModelRouterAutoConfiguration.class)
@ConditionalOnClass({ReActAgent.class, ChatModelRouter.class})
@ConditionalOnBean(ChatModelRouter.class)
@ConditionalOnProperty(prefix = "loongmain.agent", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(ReactAgentProperties.class)
@Import(ReactAgentMemoryAutoConfiguration.class)
public class ReactAgentAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "loongmain.agent.tools.web-search",
            name = "enabled", havingValue = "true", matchIfMissing = true)
    public WebSearchTool reactAgentWebSearchTool(
            ReactAgentProperties properties,
            ObjectProvider<HttpTransport> transportProvider) {
        return new WebSearchTool(
                properties.getTools().getWebSearch(), transport(transportProvider));
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "loongmain.agent.tools.weather",
            name = "enabled", havingValue = "true", matchIfMissing = true)
    public WeatherTool reactAgentWeatherTool(
            ReactAgentProperties properties,
            ObjectProvider<HttpTransport> transportProvider) {
        return new WeatherTool(
                properties.getTools().getWeather(), transport(transportProvider));
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "loongmain.agent.tools.amap",
            name = "enabled", havingValue = "true", matchIfMissing = true)
    public AmapTool reactAgentAmapTool(
            ReactAgentProperties properties,
            ObjectProvider<HttpTransport> transportProvider) {
        return new AmapTool(
                properties.getTools().getAmap(), transport(transportProvider));
    }

    /**
     * 按配置创建全部 ReActAgent。
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean
    public ReactAgentManager reactAgentManager(
            ReactAgentProperties properties,
            ChatModelRouter chatModelRouter,
            ObjectProvider<WebSearchTool> webSearchToolProvider,
            ObjectProvider<WeatherTool> weatherToolProvider,
            ObjectProvider<AmapTool> amapToolProvider,
            ObjectProvider<ReactAgentToolkitCustomizer> customizerProvider,
            ObjectProvider<ReactAgentStateStoreFactory> stateStoreFactoryProvider) {
        Duration timeout = properties.getRequestTimeout();
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException(
                    "loongmain.agent.request-timeout 必须大于 0，实际值: " + timeout);
        }

        Map<String, Object> toolCatalog = new LinkedHashMap<>();
        webSearchToolProvider.ifAvailable(
                tool -> toolCatalog.put("web-search", tool));
        weatherToolProvider.ifAvailable(
                tool -> toolCatalog.put("weather", tool));
        amapToolProvider.ifAvailable(
                tool -> toolCatalog.put("amap", tool));

        List<ReactAgentToolkitCustomizer> customizers =
                customizerProvider.orderedStream().toList();
        ReactAgentStateStoreFactory stateStoreFactory = stateStoreFactoryProvider.getIfAvailable();
        if (stateStoreFactory == null) {
            throw new IllegalStateException(
                    "没有可用的 ReactAgentStateStoreFactory，请检查 "
                            + "loongmain.agent.memory.type="
                            + properties.getMemory().getType()
                            + "，并确认已引入对应 AgentScope 存储扩展依赖");
        }
        ReactAgentFactory factory = new ReactAgentFactory(
                properties,
                chatModelRouter,
                toolCatalog,
                customizers,
                stateStoreFactory);
        return new DefaultReactAgentManager(properties, factory);
    }

    /**
     * 将 yml 中配置的每个 ReActAgent 注册为可被 HarnessAgent 动态发现的子 Agent。
     *
     * <p>注册名称使用 {@code loongmain.agent.agents} 的配置 key（即 harness 的 agent_id）；
     * 描述优先取配置中的 {@code description}，未配置时回退到 agent {@code name}，最后回退到
     * 配置 key。依赖方在 build HarnessAgent 时调用
     * {@code dynamicSubagentRegistry.bindTo(builder::subagentFactory)} 即可完成挂载，
     * 无需再手写子 Agent 名称、描述或实例。</p>
     */
    @Bean
    @ConditionalOnMissingBean
    public DynamicSubagentRegistry dynamicSubagentRegistry(
            ReactAgentManager reactAgentManager,
            ReactAgentProperties properties) {
        DynamicSubagentRegistry registry = new DynamicSubagentRegistry();
        Map<String, ReactAgentProperties.AgentConfig> agents = properties.getAgents();
        for (String agentKey : reactAgentManager.agentKeys()) {
            ReactAgentProperties.AgentConfig agentConfig = agents == null ? null : agents.get(agentKey);
            String description = agentKey;
            if (agentConfig != null) {
                if (agentConfig.getDescription() != null
                        && !agentConfig.getDescription().trim().isEmpty()) {
                    description = agentConfig.getDescription();
                } else if (agentConfig.getName() != null
                        && !agentConfig.getName().trim().isEmpty()) {
                    description = agentConfig.getName();
                }
            }
            registry.register(agentKey, description, ignored -> reactAgentManager.getAgent(agentKey));
        }
        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public ReactAgentService reactAgentService(
            ReactAgentManager reactAgentManager,
            ReactAgentProperties properties) {
        return new DefaultReactAgentService(reactAgentManager, properties);
    }

    private static HttpTransport transport(ObjectProvider<HttpTransport> transportProvider) {
        return transportProvider.getIfUnique(HttpTransportFactory::getDefault);
    }
}
