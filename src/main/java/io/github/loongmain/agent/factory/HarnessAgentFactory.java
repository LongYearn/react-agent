package io.github.loongmain.agent.factory;

import io.agentscope.core.model.Model;
import io.agentscope.core.state.AgentStateStore;
import io.agentscope.harness.agent.HarnessAgent;
import io.github.loongmain.agent.config.HarnessAgentCustomizer;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.memory.ReactAgentStateStoreFactory;
import io.github.loongmain.agent.subagent.DynamicSubagentRegistry;
import io.github.loongmain.modelrouter.chat.ChatModelRouter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * 根据 {@code loongmain.agent.harness} 配置创建 HarnessAgent。
 */
public final class HarnessAgentFactory {

    private static final Logger log = LoggerFactory.getLogger(HarnessAgentFactory.class);

    private final ReactAgentProperties properties;
    private final ChatModelRouter chatModelRouter;
    private final ReactAgentStateStoreFactory stateStoreFactory;
    private final DynamicSubagentRegistry subagentRegistry;
    private final List<HarnessAgentCustomizer> customizers;

    public HarnessAgentFactory(ReactAgentProperties properties,
                        ChatModelRouter chatModelRouter,
                        ReactAgentStateStoreFactory stateStoreFactory,
                        DynamicSubagentRegistry subagentRegistry,
                        List<HarnessAgentCustomizer> customizers) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.chatModelRouter = Objects.requireNonNull(chatModelRouter, "chatModelRouter");
        this.stateStoreFactory = Objects.requireNonNull(stateStoreFactory, "stateStoreFactory");
        this.subagentRegistry = Objects.requireNonNull(subagentRegistry, "subagentRegistry");
        this.customizers = customizers == null ? List.of() : List.copyOf(customizers);
    }

    public HarnessAgent create() {
        ReactAgentProperties.Harness config = properties.getHarness();
        if (config.getMaxIters() < 1) {
            throw new IllegalArgumentException(
                    "harness agent 的 max-iters 必须大于 0，实际值: " + config.getMaxIters());
        }

        String name = trimToNull(config.getName());
        String agentId = trimToNull(config.getAgentId());
        if (name == null && agentId == null) {
            name = "harness-agent";
        }
        if (agentId == null) {
            agentId = name;
        }
        if (name == null) {
            name = agentId;
        }
        String description = hasText(config.getDescription())
                ? config.getDescription().trim()
                : name;
        String defaultSessionId = hasText(config.getDefaultSessionId())
                ? config.getDefaultSessionId().trim()
                : hasText(properties.getDefaultSessionId())
                ? properties.getDefaultSessionId().trim()
                : "default";

        AgentStateStore stateStore = stateStoreFactory.create("harness:" + agentId);
        if (stateStore == null) {
            throw new IllegalStateException(
                    "ReactAgentStateStoreFactory 为 harness agent " + agentId + " 返回了 null");
        }

        Model model = resolveModel(agentId, config);

        HarnessAgent.Builder builder = HarnessAgent.builder()
                .name(name)
                .agentId(agentId)
                .description(description)
                .model(model)
                .stateStore(stateStore)
                .defaultSessionId(defaultSessionId)
                .maxIters(config.getMaxIters());
        if (hasText(config.getSysPrompt())) {
            builder.sysPrompt(config.getSysPrompt());
        }
        if (hasText(config.getWorkspace())) {
            builder.workspace(Path.of(config.getWorkspace().trim()));
        }
        if (config.isAutoBindSubagents()) {
            subagentRegistry.bindTo(builder::subagentFactory);
        }
        for (HarnessAgentCustomizer customizer : customizers) {
            customizer.customize(agentId, builder);
        }

        HarnessAgent agent = builder.build();
        log.info("Built HarnessAgent '{}': name={}, model={}, subagents={}",
                agentId, name, model.getModelName(),
                config.isAutoBindSubagents() ? subagentRegistry.size() : 0);
        return agent;
    }

    private Model resolveModel(String agentId, ReactAgentProperties.Harness config) {
        String provider = trimToNull(config.getProvider());
        String modelKey = trimToNull(config.getModel());
        if (provider != null && modelKey != null) {
            return chatModelRouter.getModel(provider, modelKey);
        }
        if (provider != null) {
            return chatModelRouter.getModel(provider);
        }
        if (modelKey != null) {
            String currentProvider = chatModelRouter.currentProvider();
            if (currentProvider == null) {
                throw new IllegalStateException(
                        "harness agent " + agentId
                                + " 配置了 model，但 ChatModelRouter 没有激活厂商");
            }
            return chatModelRouter.getModel(currentProvider, modelKey);
        }
        return chatModelRouter.getModel();
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
