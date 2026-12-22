package io.github.loongmain.agent.memory;

import io.agentscope.core.state.AgentStateStore;

/**
 * 为每个 agent 创建独立的 AgentStateStore。
 *
 * <p>默认实现由 {@code loongmain.agent.memory.type} 选择本地内存、文件和远程存储，并使用
 * {@code agentKey} 做命名空间隔离。也可以声明自己的 Bean 完全接管存储创建逻辑。
 */
@FunctionalInterface
public interface ReactAgentStateStoreFactory {

    AgentStateStore create(String agentKey);
}
