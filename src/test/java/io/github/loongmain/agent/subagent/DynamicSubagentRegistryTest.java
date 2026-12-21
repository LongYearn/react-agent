package io.github.loongmain.agent.subagent;

import io.agentscope.core.agent.Agent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.middleware.SubagentEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class DynamicSubagentRegistryTest {

    @Test
    void bindToPublishesNameDescriptionAndWorkingFactory() {
        DynamicSubagentRegistry registry = new DynamicSubagentRegistry();
        Agent weather = mock(Agent.class);
        registry.register("weather", "天气专家", weather);

        Map<String, BoundSubagent> bound = new LinkedHashMap<>();
        registry.bindTo((name, description, factory) ->
                bound.put(name, new BoundSubagent(description, factory)));

        assertEquals(1, bound.size());
        BoundSubagent subagent = bound.get("weather");
        assertEquals("天气专家", subagent.description());
        // 工厂只按名称解析，忽略 harness 传入的 agentName
        assertSame(weather, subagent.factory().apply("weather"));
        assertSame(weather, subagent.factory().apply("any-ignored-name"));
    }

    @Test
    void registerWithoutDescriptionFallsBackToName() {
        DynamicSubagentRegistry registry = new DynamicSubagentRegistry();
        Agent agent = mock(Agent.class);

        registry.register("weather", agent);
        registry.register("amap", "  ", agent);

        assertSame(agent, registry.resolve("weather"));
        Map<String, String> descriptions = new LinkedHashMap<>();
        registry.bindTo((name, description, factory) -> descriptions.put(name, description));
        assertEquals(Map.of("weather", "weather", "amap", "amap"), descriptions);
    }

    @Test
    void replacingProviderAffectsAlreadyBoundFactoryButKeepsDescription() {
        DynamicSubagentRegistry registry = new DynamicSubagentRegistry();
        Agent first = mock(Agent.class);
        Agent second = mock(Agent.class);
        registry.register("weather", "天气专家", first);

        Map<String, BoundSubagent> bound = new LinkedHashMap<>();
        registry.bindTo((name, description, factory) ->
                bound.put(name, new BoundSubagent(description, factory)));
        BoundSubagent subagent = bound.get("weather");
        assertSame(first, subagent.factory().apply("weather"));

        registry.replace("weather", second);
        assertSame(second, subagent.factory().apply("weather"));
        assertEquals("天气专家", subagent.description());

        // register 同名覆盖则使用新描述，并更新后续解析结果
        registry.register("weather", "新的天气专家", second);
        assertSame(second, subagent.factory().apply("weather"));
    }

    @Test
    void providerIsInvokedOnEachResolveForRuntimeChanges() {
        DynamicSubagentRegistry registry = new DynamicSubagentRegistry();
        Agent first = mock(Agent.class);
        Agent second = mock(Agent.class);
        Agent[] current = {first};
        registry.register("weather", "天气专家", ignored -> current[0]);

        assertSame(first, registry.resolve("weather"));
        current[0] = second;
        assertSame(second, registry.resolve("weather"));
    }

    @Test
    void bindToUsesSnapshotSoNewNamesNeedRebindToBePublished() {
        DynamicSubagentRegistry registry = new DynamicSubagentRegistry();
        Agent weather = mock(Agent.class);
        Agent amap = mock(Agent.class);
        registry.register("weather", weather);

        Map<String, BoundSubagent> bound = new LinkedHashMap<>();
        registry.bindTo((name, description, factory) ->
                bound.put(name, new BoundSubagent(description, factory)));
        assertEquals(1, bound.size());

        registry.register("amap", "高德地图专家", amap);
        assertTrue(registry.contains("amap"));
        assertEquals(2, registry.size());
        assertFalse(bound.containsKey("amap"));

        // 再次绑定会用最新快照补齐已有名称；旧名称的工厂仍指向注册表实时解析
        registry.bindTo((name, description, factory) ->
                bound.put(name, new BoundSubagent(description, factory)));
        assertEquals(2, bound.size());
        assertSame(amap, bound.get("amap").factory().apply("amap"));
    }

    @Test
    void removeAndMissingNamesAreReported() {
        DynamicSubagentRegistry registry = new DynamicSubagentRegistry();
        Agent agent = mock(Agent.class);
        registry.register("weather", agent);

        Map<String, BoundSubagent> bound = new LinkedHashMap<>();
        registry.bindTo((name, description, factory) ->
                bound.put(name, new BoundSubagent(description, factory)));

        registry.remove("weather");
        assertFalse(registry.contains("weather"));
        assertEquals(0, registry.size());
        assertThrows(IllegalStateException.class,
                () -> bound.get("weather").factory().apply("weather"));
        assertThrows(IllegalStateException.class, () -> registry.resolve("weather"));
        assertThrows(IllegalArgumentException.class, () -> registry.remove("weather"));
        assertThrows(IllegalArgumentException.class, () -> registry.replace("weather", agent));
    }

    @Test
    void rejectsNullOrBlankArguments() {
        DynamicSubagentRegistry registry = new DynamicSubagentRegistry();
        Agent agent = mock(Agent.class);

        assertThrows(IllegalArgumentException.class, () -> registry.register(null, agent));
        assertThrows(IllegalArgumentException.class, () -> registry.register("  ", agent));
        assertThrows(IllegalArgumentException.class, () -> registry.register("weather", (Agent) null));
        assertThrows(IllegalArgumentException.class, () -> registry.register("weather", (SubagentProvider) null));
        assertThrows(IllegalArgumentException.class, () -> registry.replace("weather", agent));
        assertThrows(IllegalArgumentException.class, () -> registry.remove("weather"));
        assertThrows(IllegalArgumentException.class, () -> registry.bindTo(null));
    }

    @Test
    void bindToRealHarnessAgentBuilderExposesSubagentWithDescription(@TempDir Path workspace) {
        DynamicSubagentRegistry registry = new DynamicSubagentRegistry();
        Agent weather = mock(Agent.class);
        registry.register("weather-guide", "天气专家", weather);

        HarnessAgent.Builder builder = HarnessAgent.builder();
        registry.bindTo(builder::subagentFactory);

        List<SubagentEntry> entries = builder.buildSubagentEntries(workspace);
        SubagentEntry entry = entries.stream()
                .filter(candidate -> "weather-guide".equals(candidate.name()))
                .findFirst()
                .orElseThrow();
        assertEquals("天气专家", entry.description());
        // build 出来的 SubagentEntry 会走 harness 自带的 custom factory 包装，最终返回同一 ReActAgent
        assertSame(weather, entry.factory().create(RuntimeContext.empty()));
    }

    private record BoundSubagent(String description, Function<String, Agent> factory) {
    }
}
