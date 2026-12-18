package io.github.loongmain.agent;

import io.agentscope.core.state.AgentStateStore;

/**
 * 为每个 agent 创建独立的 AgentStateStore。
 *
 * <p>默认实现为每个 agent 创建一个 {@code InMemoryAgentStateStore}。如果后续要换成 Redis 或
 * 数据库，可以提供自己的 Bean，并使用 {@code agentKey} 做命名空间隔离。
 */
@FunctionalInterface
public interface ReactAgentStateStoreFactory {

    AgentStateStore create(String agentKey);
}
