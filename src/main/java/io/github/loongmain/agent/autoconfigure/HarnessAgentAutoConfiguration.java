package io.github.loongmain.agent.autoconfigure;

import io.agentscope.harness.agent.HarnessAgent;
import io.github.loongmain.agent.config.HarnessAgentCustomizer;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.factory.HarnessAgentFactory;
import io.github.loongmain.agent.manager.DefaultHarnessAgentManager;
import io.github.loongmain.agent.manager.HarnessAgentManager;
import io.github.loongmain.agent.memory.ReactAgentStateStoreFactory;
import io.github.loongmain.agent.subagent.DynamicSubagentRegistry;
import io.github.loongmain.modelrouter.chat.ChatModelRouter;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

import java.util.List;

/**
 * HarnessAgent 自动配置。
 *
 * <p>当依赖方引入 {@code agentscope-harness} 后，本自动配置会读取
 * {@code loongmain.agent.harness} 创建 HarnessAgent，并在
 * {@code loongmain.agent.harness.auto-bind-subagents=true}（默认）时把
 * {@link DynamicSubagentRegistry} 中的全部子 Agent 通过
 * {@code HarnessAgent.Builder.subagentFactory(...)} 绑定到该 HarnessAgent。
 */
@AutoConfiguration(after = ReactAgentAutoConfiguration.class)
@ConditionalOnClass(HarnessAgent.class)
@ConditionalOnBean({ChatModelRouter.class, DynamicSubagentRegistry.class,
        ReactAgentStateStoreFactory.class})
@ConditionalOnProperty(prefix = "loongmain.agent", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@ConditionalOnProperty(prefix = "loongmain.agent.harness", name = "enabled",
        havingValue = "true", matchIfMissing = true)
@ConditionalOnMissingBean({HarnessAgent.class, HarnessAgentManager.class})
@EnableConfigurationProperties(ReactAgentProperties.class)
public class HarnessAgentAutoConfiguration {

    @Bean(destroyMethod = "close")
    @ConditionalOnMissingBean
    public HarnessAgentManager harnessAgentManager(
            ReactAgentProperties properties,
            ChatModelRouter chatModelRouter,
            ReactAgentStateStoreFactory stateStoreFactory,
            DynamicSubagentRegistry subagentRegistry,
            ObjectProvider<HarnessAgentCustomizer> customizers) {
        HarnessAgentFactory factory = new HarnessAgentFactory(
                properties, chatModelRouter, stateStoreFactory, subagentRegistry,
                customizers.orderedStream().toList());
        return new DefaultHarnessAgentManager(factory.create());
    }

    @Bean(destroyMethod = "")
    @ConditionalOnMissingBean
    public HarnessAgent harnessAgent(HarnessAgentManager manager) {
        return manager.getAgent();
    }
}
