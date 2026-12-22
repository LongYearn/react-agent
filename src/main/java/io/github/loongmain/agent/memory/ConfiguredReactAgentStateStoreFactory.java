package io.github.loongmain.agent.memory;

import io.agentscope.core.state.AgentStateStore;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 默认的 ReactAgentStateStoreFactory。
 *
 * <p>多个 agent 共享同一个后端 AgentStateStore，每个 agent 拿到一个带命名空间的包装器，
 * 从而在 Redis/MySQL/MongoDB 等远程存储中依然保持 agent 之间的会话隔离。
 */
public final class ConfiguredReactAgentStateStoreFactory
        implements ReactAgentStateStoreFactory, AutoCloseable {

    private final AgentStateStore backingStore;
    private final boolean closeBackingStore;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public ConfiguredReactAgentStateStoreFactory(AgentStateStore backingStore,
                                          boolean closeBackingStore) {
        this.backingStore = Objects.requireNonNull(backingStore, "backingStore");
        this.closeBackingStore = closeBackingStore;
    }

    @Override
    public AgentStateStore create(String agentKey) {
        if (closed.get()) {
            throw new IllegalStateException("会话存储工厂已经关闭");
        }
        return new NamespacedAgentStateStore(agentKey, backingStore);
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true) && closeBackingStore) {
            backingStore.close();
        }
    }
}
