package io.github.loongmain.agent.service;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.manager.ReactAgentManager;
import reactor.core.publisher.Mono;

import java.util.Objects;
import java.util.UUID;

/**
 * {@link ReactAgentService} 默认实现。
 */
public class DefaultReactAgentService implements ReactAgentService {

    private final ReactAgentManager agentManager;
    private final ReactAgentProperties properties;

    public DefaultReactAgentService(ReactAgentManager agentManager,
                             ReactAgentProperties properties) {
        this.agentManager = Objects.requireNonNull(agentManager, "agentManager");
        this.properties = Objects.requireNonNull(properties, "properties");
    }

    @Override
    public Mono<ReactAgentChatResponse> chatAsync(ReactAgentChatRequest request) {
        return Mono.defer(() -> {
            if (request == null) {
                return Mono.error(new IllegalArgumentException("对话请求不能为 null"));
            }
            if (request.message() == null || request.message().isBlank()) {
                return Mono.error(new IllegalArgumentException("message 不能为空"));
            }

            String agentKey = resolveAgentKey(request.agentKey());
            ReActAgent agent = agentManager.getAgent(agentKey);
            String userId = resolveUserId(request.userId());
            String sessionId = hasText(request.sessionId())
                    ? request.sessionId().trim()
                    : UUID.randomUUID().toString();
            RuntimeContext context = RuntimeContext.builder()
                    .userId(userId)
                    .sessionId(sessionId)
                    .build();

            return agent.call(request.message(), context)
                    .map(reply -> new ReactAgentChatResponse(
                            agentKey,
                            userId,
                            sessionId,
                            textOf(reply)));
        }).timeout(properties.getRequestTimeout());
    }

    @Override
    public ReactAgentChatResponse chat(ReactAgentChatRequest request) {
        return chatAsync(request).block();
    }

    @Override
    public void clearContext(String agentKey, String userId, String sessionId) {
        if (!hasText(sessionId)) {
            throw new IllegalArgumentException("sessionId 不能为空");
        }
        agentManager.clearContext(resolveAgentKey(agentKey), userId, sessionId);
    }

    private String resolveAgentKey(String agentKey) {
        if (hasText(agentKey)) {
            return agentKey.trim();
        }
        String defaultAgentKey = agentManager.defaultAgentKey();
        if (defaultAgentKey == null) {
            throw new IllegalStateException(
                    "没有配置任何 ReactAgent，请检查 loongmain.agent.agents");
        }
        return defaultAgentKey;
    }

    private String resolveUserId(String userId) {
        if (hasText(userId)) {
            return userId.trim();
        }
        if (hasText(properties.getDefaultUserId())) {
            return properties.getDefaultUserId().trim();
        }
        return "anonymous";
    }

    private static String textOf(Msg msg) {
        if (msg == null) {
            return "";
        }
        String text = msg.getTextContent();
        return text == null ? "" : text;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
