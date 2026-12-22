package io.github.loongmain.agent.memory;

import io.agentscope.core.state.AgentStateStore;
import io.agentscope.core.state.State;
import io.agentscope.core.state.VersionedState;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * 为多个 agent 共享同一个后端 AgentStateStore 时提供 agent 级别的会话隔离。
 *
 * <p>AgentScope 的 {@link AgentStateStore} 使用 {@code (userId, sessionId)} 作为槽位。
 * 不同 agent 如果直接共享同一个 store，会让相同 userId/sessionId 的会话互相串扰。
 * 本类通过给 userId 增加 agent 命名空间来隔离不同 agent 的会话。
 */
public final class NamespacedAgentStateStore implements AgentStateStore {

    private static final String PREFIX = "__react_agent__:";
    private static final String ANONYMOUS_USER = "__anon__";

    private final String agentNamespace;
    private final AgentStateStore delegate;

    public NamespacedAgentStateStore(String agentKey, AgentStateStore delegate) {
        if (agentKey == null || agentKey.isBlank()) {
            throw new IllegalArgumentException("agentKey 不能为空");
        }
        this.agentNamespace = namespaceOf(agentKey);
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public void save(String userId, String sessionId, String key, State value) {
        delegate.save(namespacedUser(userId), sessionId, key, value);
    }

    @Override
    public boolean supportsVersioning() {
        return delegate.supportsVersioning();
    }

    @Override
    public <T extends State> VersionedState<T> getVersioned(
            String userId, String sessionId, String key, Class<T> type) {
        return delegate.getVersioned(namespacedUser(userId), sessionId, key, type);
    }

    @Override
    public long saveIfVersion(
            String userId, String sessionId, String key, State value, long expectedVersion) {
        return delegate.saveIfVersion(
                namespacedUser(userId), sessionId, key, value, expectedVersion);
    }

    @Override
    public void save(String userId,
                     String sessionId,
                     String key,
                     List<? extends State> values) {
        delegate.save(namespacedUser(userId), sessionId, key, values);
    }

    @Override
    public <T extends State> Optional<T> get(
            String userId, String sessionId, String key, Class<T> type) {
        return delegate.get(namespacedUser(userId), sessionId, key, type);
    }

    @Override
    public <T extends State> List<T> getList(
            String userId, String sessionId, String key, Class<T> itemType) {
        return delegate.getList(namespacedUser(userId), sessionId, key, itemType);
    }

    @Override
    public boolean exists(String userId, String sessionId) {
        return delegate.exists(namespacedUser(userId), sessionId);
    }

    @Override
    public void delete(String userId, String sessionId) {
        delegate.delete(namespacedUser(userId), sessionId);
    }

    @Override
    public void delete(String userId, String sessionId, String key) {
        delegate.delete(namespacedUser(userId), sessionId, key);
    }

    @Override
    public Set<String> listSessionIds(String userId) {
        return delegate.listSessionIds(namespacedUser(userId));
    }

    @Override
    public void close() {
        // The shared backing store is closed by its owner.
    }

    private String namespacedUser(String userId) {
        String normalized = userId == null || userId.isBlank() ? ANONYMOUS_USER : userId;
        return PREFIX + agentNamespace + ":" + normalized;
    }

    private static String namespaceOf(String agentKey) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(agentKey.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 8);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }
}
