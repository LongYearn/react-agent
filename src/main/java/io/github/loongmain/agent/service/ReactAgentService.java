package io.github.loongmain.agent.service;

import reactor.core.publisher.Mono;

/**
 * 多 agent 对话服务。
 *
 * <p>请求中通过 {@code agentKey} 选择 agent；同一个
 * {@code agentKey + userId + sessionId} 的对话会自动延续。
 */
public interface ReactAgentService {

    /**
     * 非阻塞地执行一轮对话。
     */
    Mono<ReactAgentChatResponse> chatAsync(ReactAgentChatRequest request);

    /**
     * 阻塞地执行一轮对话。
     */
    ReactAgentChatResponse chat(ReactAgentChatRequest request);

    /**
     * 清空指定 agent 下一个会话的上下文。
     */
    void clearContext(String agentKey, String userId, String sessionId);
}
