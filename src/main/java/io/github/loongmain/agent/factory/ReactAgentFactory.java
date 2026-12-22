package io.github.loongmain.agent.factory;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.model.Model;
import io.agentscope.core.state.AgentStateStore;
import io.agentscope.core.tool.Toolkit;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.config.ReactAgentToolkitCustomizer;
import io.github.loongmain.agent.mcp.McpServerRegistrar;
import io.github.loongmain.agent.memory.ReactAgentStateStoreFactory;
import io.github.loongmain.agent.prompt.ReactAgentPrompts;
import io.github.loongmain.modelrouter.chat.ChatModelRouter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * 根据配置创建单个 ReActAgent。
 */
public final class ReactAgentFactory {

    private static final Logger log = LoggerFactory.getLogger(ReactAgentFactory.class);

    private final ReactAgentProperties properties;
    private final ChatModelRouter chatModelRouter;
    private final Map<String, Object> toolCatalog;
    private final List<ReactAgentToolkitCustomizer> customizers;
    private final ReactAgentStateStoreFactory stateStoreFactory;
    private final McpServerRegistrar mcpServerRegistrar;

    public ReactAgentFactory(ReactAgentProperties properties,
                      ChatModelRouter chatModelRouter,
                      Map<String, Object> toolCatalog,
                      List<ReactAgentToolkitCustomizer> customizers,
                      ReactAgentStateStoreFactory stateStoreFactory) {
        this.properties = Objects.requireNonNull(properties, "properties");
        this.chatModelRouter = Objects.requireNonNull(chatModelRouter, "chatModelRouter");
        this.toolCatalog = Map.copyOf(toolCatalog);
        this.customizers = customizers == null ? List.of() : List.copyOf(customizers);
        this.stateStoreFactory = Objects.requireNonNull(stateStoreFactory, "stateStoreFactory");
        this.mcpServerRegistrar = new McpServerRegistrar(properties.getMcp());
    }

    public ReactAgentInstance create(String agentKey, ReactAgentProperties.AgentConfig config) {
        if (agentKey == null || agentKey.isBlank()) {
            throw new IllegalArgumentException("agent key 不能为空");
        }
        if (config == null) {
            throw new IllegalArgumentException("agent 配置不能为 null: " + agentKey);
        }
        if (config.getMaxIters() < 1) {
            throw new IllegalArgumentException(
                    "agent " + agentKey + " 的 max-iters 必须大于 0，实际值: "
                            + config.getMaxIters());
        }

        Toolkit toolkit = new Toolkit();
        try {
            registerBuiltInTools(agentKey, config, toolkit);
            for (ReactAgentToolkitCustomizer customizer : customizers) {
                customizer.customize(agentKey, toolkit);
            }
            mcpServerRegistrar.register(toolkit, agentKey, config.getMcpServers());

            AgentStateStore stateStore = stateStoreFactory.create(agentKey);
            if (stateStore == null) {
                throw new IllegalStateException(
                        "ReactAgentStateStoreFactory 为 agent " + agentKey + " 返回了 null");
            }

            Model model = resolveModel(agentKey, config);
            String name = hasText(config.getName()) ? config.getName().trim() : agentKey;
            String systemPrompt = hasText(config.getSysPrompt())
                    ? config.getSysPrompt()
                    : ReactAgentPrompts.DEFAULT_SYSTEM_PROMPT;
            String defaultSessionId = hasText(properties.getDefaultSessionId())
                    ? properties.getDefaultSessionId().trim()
                    : "default";

            ReActAgent.Builder builder = ReActAgent.builder()
                    .name(name)
                    .sysPrompt(systemPrompt)
                    .model(model)
                    .toolkit(toolkit)
                    .stateStore(stateStore)
                    .defaultSessionId(defaultSessionId)
                    .maxIters(config.getMaxIters());
            if (hasText(config.getDescription())) {
                builder.description(config.getDescription().trim());
            }

            ReActAgent agent = builder.build();
            log.info("Built ReactAgent '{}': name={}, model={}, tools={}, mcpServers={}",
                    agentKey, name, model.getModelName(), selectedTools(config),
                    config.getMcpServers());
            return new ReactAgentInstance(agentKey, config, agent, toolkit, stateStore);
        } catch (RuntimeException ex) {
            toolkit.closeMcpClients();
            throw ex;
        }
    }

    private void registerBuiltInTools(String agentKey,
                                      ReactAgentProperties.AgentConfig config,
                                      Toolkit toolkit) {
        Set<String> requested = config.getTools();
        if (requested == null) {
            toolCatalog.values().forEach(toolkit::registerTool);
            return;
        }
        for (String name : requested) {
            String normalized = normalizeToolName(name);
            Object tool = toolCatalog.get(normalized);
            if (tool == null) {
                throw new IllegalArgumentException(
                        "agent " + agentKey + " 引用了不可用的内置工具: " + name
                                + "，可选工具: " + toolCatalog.keySet());
            }
            toolkit.registerTool(tool);
        }
    }

    private Model resolveModel(String agentKey, ReactAgentProperties.AgentConfig config) {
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
                        "agent " + agentKey + " 配置了 model，但 ChatModelRouter 没有激活厂商");
            }
            return chatModelRouter.getModel(currentProvider, modelKey);
        }
        return chatModelRouter.getModel();
    }

    private static Set<String> selectedTools(ReactAgentProperties.AgentConfig config) {
        return config.getTools() == null ? null : config.getTools();
    }

    private static String normalizeToolName(String toolName) {
        return toolName == null
                ? ""
                : toolName.trim().toLowerCase(Locale.ROOT).replace('_', '-');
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
