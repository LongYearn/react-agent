package io.github.loongmain.agent.manager;

import io.agentscope.core.ReActAgent;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.factory.ReactAgentFactory;
import io.github.loongmain.agent.factory.ReactAgentInstance;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@link ReactAgentManager} 默认实现。
 */
public class DefaultReactAgentManager implements ReactAgentManager {

    private final Map<String, ReactAgentInstance> instances;
    private final AtomicBoolean closed = new AtomicBoolean(false);
    private final String defaultAgentKey;

    public DefaultReactAgentManager(ReactAgentProperties properties, ReactAgentFactory factory) {
        Map<String, ReactAgentInstance> created = new LinkedHashMap<>();
        try {
            for (Map.Entry<String, ReactAgentProperties.AgentConfig> entry
                    : properties.getAgents().entrySet()) {
                String agentKey = entry.getKey();
                created.put(agentKey, factory.create(agentKey, entry.getValue()));
            }
        } catch (RuntimeException ex) {
            closeInstances(created);
            throw ex;
        }
        this.instances = created;

        String configuredDefault = trimToNull(properties.getDefaultAgent());
        if (configuredDefault != null) {
            if (!instances.containsKey(configuredDefault)) {
                closeInstances(instances);
                throw new IllegalArgumentException(
                        "loongmain.agent.default-agent 指向不存在的 agent: " + configuredDefault
                                + "，可选 agent: " + instances.keySet());
            }
            this.defaultAgentKey = configuredDefault;
        } else {
            this.defaultAgentKey = instances.keySet().stream().findFirst().orElse(null);
        }
    }

    @Override
    public ReActAgent getAgent() {
        String agentKey = defaultAgentKey;
        if (agentKey == null) {
            throw new IllegalStateException(
                    "没有配置任何 ReactAgent，请检查 loongmain.agent.agents");
        }
        return getAgent(agentKey);
    }

    @Override
    public ReActAgent getAgent(String agentKey) {
        ReactAgentInstance instance = instances.get(agentKey);
        if (instance == null) {
            throw new IllegalArgumentException(
                    "未配置的 agent: " + agentKey + "，可选 agent: " + instances.keySet());
        }
        return instance.agent();
    }

    @Override
    public Set<String> agentKeys() {
        return Collections.unmodifiableSet(new LinkedHashSet<>(instances.keySet()));
    }

    @Override
    public String defaultAgentKey() {
        return defaultAgentKey;
    }

    @Override
    public void clearContext(String agentKey, String userId, String sessionId) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("sessionId 不能为空");
        }
        ReactAgentInstance instance = instances.get(agentKey != null && !agentKey.isBlank()
                ? agentKey
                : defaultAgentKey);
        if (instance == null) {
            throw new IllegalArgumentException(
                    "未配置的 agent: " + agentKey + "，可选 agent: " + instances.keySet());
        }
        instance.agent().clearContext(userId, sessionId.trim());
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            closeInstances(instances);
        }
    }

    private static void closeInstances(Map<String, ReactAgentInstance> instances) {
        for (ReactAgentInstance instance : instances.values()) {
            try {
                instance.sourceToolkit().closeMcpClients();
            } catch (RuntimeException ignored) {
                // Continue closing remaining agents.
            }
            try {
                instance.agent().close();
            } catch (RuntimeException ignored) {
                // Continue closing remaining agents.
            }
        }
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
