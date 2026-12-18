package io.github.loongmain.agent;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.model.transport.HttpTransport;
import io.agentscope.core.model.transport.HttpTransportFactory;
import io.agentscope.core.state.InMemoryAgentStateStore;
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

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Loong Agent 自动配置。
 *
 * <p>读取 {@code loong-agent.agents} 中的每个 agent 配置，分别创建独立的 ReActAgent、
 * Toolkit 和 AgentStateStore，并通过 {@link LoongAgentManager} 按 agent key 获取。
 */
@AutoConfiguration(after = ChatModelRouterAutoConfiguration.class)
@ConditionalOnClass({ReActAgent.class, ChatModelRouter.class})
@ConditionalOnBean(ChatModelRouter.class)
@ConditionalOnProperty(prefix = "loong-agent", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@EnableConfigurationProperties(LoongAgentProperties.class)
public class LoongAgentAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "loong-agent.tools.web-search",
            name = "enabled", havingValue = "true", matchIfMissing = true)
    public WebSearchTool loongAgentWebSearchTool(
            LoongAgentProperties properties,
            ObjectProvider<HttpTransport> transportProvider) {
        return new WebSearchTool(
                properties.getTools().getWebSearch(), transport(transportProvider));
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "loong-agent.tools.weather",
            name = "enabled", havingValue = "true", matchIfMissing = true)
    public WeatherTool loongAgentWeatherTool(
            LoongAgentProperties properties,
            ObjectProvider<HttpTransport> transportProvider) {
        return new WeatherTool(
                properties.getTools().getWeather(), transport(transportProvider));
    }

    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "loong-agent.tools.amap",
            name = "enabled", havingValue = "true", matchIfMissing = true)
    public AmapTool loongAgentAmapTool(
            LoongAgentProperties properties,
            ObjectProvider<HttpTransport> transportProvider) {
        return new AmapTool(
                properties.getTools().getAmap(), transport(transportProvider));
    }

    /**
     * 默认每个 agent 使用独立的本地内存会话存储。
     */
    @Bean
    @ConditionalOnMissingBean
    public LoongAgentStateStoreFactory loongAgentStateStoreFactory() {
        return agentKey -> new InMemoryAgentStateStore();
    }

    /**
     * 按配置创建全部 ReActAgent。
     */
    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean
    public LoongAgentManager loongAgentManager(
            LoongAgentProperties properties,
            ChatModelRouter chatModelRouter,
            ObjectProvider<WebSearchTool> webSearchToolProvider,
            ObjectProvider<WeatherTool> weatherToolProvider,
            ObjectProvider<AmapTool> amapToolProvider,
            ObjectProvider<LoongAgentToolkitCustomizer> customizerProvider,
            LoongAgentStateStoreFactory stateStoreFactory) {
        Duration timeout = properties.getRequestTimeout();
        if (timeout == null || timeout.isZero() || timeout.isNegative()) {
            throw new IllegalArgumentException(
                    "loong-agent.request-timeout 必须大于 0，实际值: " + timeout);
        }

        Map<String, Object> toolCatalog = new LinkedHashMap<>();
        webSearchToolProvider.ifAvailable(
                tool -> toolCatalog.put("web-search", tool));
        weatherToolProvider.ifAvailable(
                tool -> toolCatalog.put("weather", tool));
        amapToolProvider.ifAvailable(
                tool -> toolCatalog.put("amap", tool));

        List<LoongAgentToolkitCustomizer> customizers =
                customizerProvider.orderedStream().toList();
        LoongAgentFactory factory = new LoongAgentFactory(
                properties,
                chatModelRouter,
                toolCatalog,
                customizers,
                stateStoreFactory);
        return new DefaultLoongAgentManager(properties, factory);
    }

    @Bean
    @ConditionalOnMissingBean
    public LoongAgentService loongAgentService(
            LoongAgentManager loongAgentManager,
            LoongAgentProperties properties) {
        return new DefaultLoongAgentService(loongAgentManager, properties);
    }

    private static HttpTransport transport(ObjectProvider<HttpTransport> transportProvider) {
        return transportProvider.getIfUnique(HttpTransportFactory::getDefault);
    }
}
