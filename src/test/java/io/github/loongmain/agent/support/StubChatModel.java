package io.github.loongmain.agent.support;

import io.agentscope.core.message.Msg;
import io.agentscope.core.message.TextBlock;
import io.agentscope.core.model.ChatResponse;
import io.agentscope.core.model.ChatUsage;
import io.agentscope.core.model.GenerateOptions;
import io.agentscope.core.model.Model;
import io.agentscope.core.model.ToolSchema;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 测试用模型：记录 AgentScope 发来的消息和工具列表，并返回固定文本。
 */
public final class StubChatModel implements Model {

    private final String name;
    private final String reply;
    private final List<List<Msg>> messageCalls = new CopyOnWriteArrayList<>();
    private final List<List<ToolSchema>> toolCalls = new CopyOnWriteArrayList<>();

    public StubChatModel(String name, String reply) {
        this.name = name;
        this.reply = reply;
    }

    @Override
    public Flux<ChatResponse> stream(List<Msg> messages,
                                     List<ToolSchema> tools,
                                     GenerateOptions options) {
        messageCalls.add(List.copyOf(messages));
        toolCalls.add(tools == null ? List.of() : List.copyOf(tools));
        return Flux.just(ChatResponse.builder()
                .content(List.of(TextBlock.builder().text(reply).build()))
                .usage(ChatUsage.builder().inputTokens(10).outputTokens(5).build())
                .finishReason("stop")
                .build());
    }

    @Override
    public String getModelName() {
        return name;
    }

    public List<List<Msg>> messageCalls() {
        return messageCalls;
    }

    public List<List<ToolSchema>> toolCalls() {
        return toolCalls;
    }
}
