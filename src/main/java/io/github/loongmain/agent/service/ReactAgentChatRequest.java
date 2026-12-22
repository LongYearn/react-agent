package io.github.loongmain.agent.service;

/**
 * 多 agent 对话请求。
 *
 * @param agentKey agent key；为空时使用默认 agent
 * @param userId 用户标识；为空时使用配置的默认用户
 * @param sessionId 会话标识；为空时生成新的会话标识
 * @param message 用户消息
 */
public record ReactAgentChatRequest(
        String agentKey,
        String userId,
        String sessionId,
        String message) {
}
