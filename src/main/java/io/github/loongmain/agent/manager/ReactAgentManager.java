package io.github.loongmain.agent.manager;

import io.agentscope.core.ReActAgent;

import java.util.Set;

/**
 * 管理配置文件中定义的多个 ReActAgent。
 *
 * <p>每个 agent 有独立的 {@code AgentStateStore} 和 Toolkit，互不共享对话状态。
 */
public interface ReactAgentManager extends AutoCloseable {

    /**
     * 获取默认 agent。
     */
    ReActAgent getAgent();

    /**
     * 按配置 key 获取 agent。
     */
    ReActAgent getAgent(String agentKey);

    /**
     * 所有已配置 agent 的 key。
     */
    Set<String> agentKeys();

    /**
     * 默认 agent key；没有配置 agent 时返回 {@code null}。
     */
    String defaultAgentKey();

    /**
     * 清空指定 agent 下一个会话的上下文。
     */
    void clearContext(String agentKey, String userId, String sessionId);

    /**
     * 释放所有 agent 和 MCP 客户端资源。
     */
    @Override
    void close();
}
