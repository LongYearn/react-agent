package io.github.loongmain.agent;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.model.transport.HttpTransport;
import io.agentscope.core.model.transport.HttpTransportFactory;
import io.github.loongmain.agent.tool.AmapTool;
import io.github.loongmain.agent.tool.WebSearchTool;
import io.github.loongmain.agent.tool.WeatherTool;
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
