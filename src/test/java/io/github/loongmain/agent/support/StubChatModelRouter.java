package io.github.loongmain.agent.support;

import io.agentscope.core.model.Model;
import io.github.loongmain.modelrouter.chat.ChatModelRouter;

import java.util.Map;
import java.util.Set;

/**
 * 测试用 ChatModelRouter：按 modelKey 返回不同的 StubChatModel。
 */
public final class StubChatModelRouter implements ChatModelRouter {

    private final Map<String, StubChatModel> models;
    private final StubChatModel defaultModel;

    public StubChatModelRouter(Map<String, StubChatModel> models, StubChatModel defaultModel) {
        this.models = models;
        this.defaultModel = defaultModel;
    }

    @Override
    public Model getModel() {
        return defaultModel;
    }

    @Override
    public Model getModel(String provider) {
        return defaultModel;
    }

    @Override
    public Model getModel(String provider, String modelKey) {
        return models.getOrDefault(modelKey, defaultModel);
    }

    @Override
    public Set<String> providers() {
        return Set.of("stub");
    }

    @Override
    public Set<String> modelKeys(String provider) {
        return models.keySet();
    }

    @Override
    public String defaultModelKeyOf(String provider) {
        return models.keySet().stream().findFirst().orElse("default");
    }

    @Override
    public void switchProvider(String provider) {
    }

    @Override
    public String currentProvider() {
        return "stub";
    }
}
