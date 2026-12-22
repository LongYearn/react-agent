package io.github.loongmain.agent.service;

/**
 * 多 agent 对话响应。
 *
 * @param agentKey 实际使用的 agent key
 * @param userId 实际使用的用户标识
 * @param sessionId 实际使用的会话标识
 * @param reply 智能体回复
 */
public record ReactAgentChatResponse(
        String agentKey,
        String userId,
        String sessionId,
        String reply) {
}
