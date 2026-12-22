package io.github.loongmain.agent.autoconfigure;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.model.ToolSchema;
import io.agentscope.core.state.InMemoryAgentStateStore;
import io.agentscope.core.state.State;
import io.agentscope.harness.agent.HarnessAgent;
import io.agentscope.harness.agent.middleware.SubagentEntry;
import io.github.loongmain.agent.autoconfigure.ReactAgentAutoConfiguration;
import io.github.loongmain.agent.config.ReactAgentProperties;
import io.github.loongmain.agent.manager.ReactAgentManager;
import io.github.loongmain.agent.service.ReactAgentChatRequest;
import io.github.loongmain.agent.service.ReactAgentChatResponse;
import io.github.loongmain.agent.service.ReactAgentService;
import io.github.loongmain.agent.subagent.DynamicSubagentRegistry;
import io.github.loongmain.agent.support.StubChatModel;
import io.github.loongmain.agent.support.StubChatModelRouter;
import io.github.loongmain.modelrouter.chat.ChatModelRouter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReactAgentAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ReactAgentAutoConfiguration.class))
            .withUserConfiguration(StubRouterConfiguration.class)
            .withPropertyValues(
                    "loongmain.agent.default-agent=agent-a",
                    "loongmain.agent.request-timeout=10s",
                    "loongmain.agent.agents.agent-a.name=Agent A",
                    "loongmain.agent.agents.agent-a.provider=stub",
                    "loongmain.agent.agents.agent-a.model=stub-a",
                    "loongmain.agent.agents.agent-a.sys-prompt=你是 Agent A",
                    "loongmain.agent.agents.agent-a.tools[0]=web-search",
                    "loongmain.agent.agents.agent-a.tools[1]=weather",
                    "loongmain.agent.agents.agent-b.name=Agent B",
                    "loongmain.agent.agents.agent-b.provider=stub",
                    "loongmain.agent.agents.agent-b.model=stub-b",
                    "loongmain.agent.agents.agent-b.sys-prompt=你是 Agent B",
                    "loongmain.agent.agents.agent-b.tools[0]=weather");

    @Test
    void createsMultipleAgentsWithIndependentContextsAndSelectedTools() {
        contextRunner.run(context -> {
            assertNull(context.getStartupFailure());
            StubModels models = context.getBean(StubModels.class);
            ReactAgentManager manager = context.getBean(ReactAgentManager.class);
            ReactAgentService service = context.getBean(ReactAgentService.class);

            assertEquals(List.of("agent-a", "agent-b"), List.copyOf(manager.agentKeys()));
            assertEquals("agent-a", manager.defaultAgentKey());
            assertEquals(2, manager.agentKeys().size());

            ReActAgent agentA = manager.getAgent("agent-a");
            ReActAgent agentB = manager.getAgent("agent-b");
            assertNotNull(agentA);
            assertNotNull(agentB);
            assertNotSame(agentA, agentB);
            assertThrows(IllegalArgumentException.class, () -> manager.getAgent("missing"));

            ReactAgentChatResponse firstA = service.chat(new ReactAgentChatRequest(
                    "agent-a", "user-1", null, "A 的第一句话"));
            assertNotNull(firstA.sessionId());
            assertEquals("agent-a", firstA.agentKey());
            assertEquals("回复 A", firstA.reply());

            ReactAgentChatResponse firstB = service.chat(new ReactAgentChatRequest(
                    "agent-b", "user-1", firstA.sessionId(), "B 的第一句话"));
            assertEquals("agent-b", firstB.agentKey());
            assertEquals("回复 B", firstB.reply());

            // Agent B 必须看不到 Agent A 的会话内容，即使 userId/sessionId 相同。
            String bFirst = texts(models.modelB.messageCalls().get(0));
            assertTrue(bFirst.contains("你是 Agent B"));
            assertTrue(bFirst.contains("B 的第一句话"));
            assertFalse(bFirst.contains("A 的第一句话"));

            service.chat(new ReactAgentChatRequest(
                    "agent-b", "user-1", firstA.sessionId(), "B 的第二句话"));
            String bSecond = texts(models.modelB.messageCalls().get(1));
            assertTrue(bSecond.contains("B 的第一句话"));
            assertTrue(bSecond.contains("B 的第二句话"));

            service.chat(new ReactAgentChatRequest(
                    "agent-a", "user-1", firstA.sessionId(), "A 的第二句话"));
            String aSecond = texts(models.modelA.messageCalls().get(1));
            assertTrue(aSecond.contains("你是 Agent A"));
            assertTrue(aSecond.contains("A 的第一句话"));
            assertTrue(aSecond.contains("A 的第二句话"));
            assertFalse(aSecond.contains("B 的第一句话"));

            ReactAgentChatResponse defaultResponse = service.chat(
                    new ReactAgentChatRequest(null, "user-2", null, "默认 Agent"));
            assertEquals("agent-a", defaultResponse.agentKey());

            List<String> aTools = models.modelA.toolCalls().get(0).stream()
                    .map(ToolSchema::getName)
                    .toList();
            assertTrue(aTools.contains("web_search"));
            assertTrue(aTools.contains("weather_forecast"));
            assertFalse(aTools.contains("amap_geocode"));
            assertFalse(aTools.contains("amap_reverse_geocode"));
            assertFalse(aTools.contains("amap_search_nearby"));

            List<String> bTools = models.modelB.toolCalls().get(0).stream()
                    .map(ToolSchema::getName)
                    .toList();
            assertTrue(bTools.contains("weather_forecast"));
            assertFalse(bTools.contains("web_search"));
            assertFalse(bTools.contains("amap_geocode"));

            service.clearContext("agent-b", "user-1", firstA.sessionId());
            service.chat(new ReactAgentChatRequest(
                    "agent-b", "user-1", firstA.sessionId(), "B 重新开始"));
            String afterClear = texts(
                    models.modelB.messageCalls().get(models.modelB.messageCalls().size() - 1));
            assertTrue(afterClear.contains("B 重新开始"));
            assertFalse(afterClear.contains("B 的第一句话"));
            assertFalse(afterClear.contains("B 的第二句话"));
        });
    }

    @Test
    void bindsMcpConfiguration() {
        contextRunner
                .withPropertyValues(
                        "loongmain.agent.mcp.enabled=false",
                        "loongmain.agent.mcp.fail-fast=false",
                        "loongmain.agent.mcp.servers.local.transport=streamable-http",
                        "loongmain.agent.mcp.servers.local.url=http://localhost:9000/mcp",
                        "loongmain.agent.mcp.servers.local.headers.Authorization=Bearer token",
                        "loongmain.agent.mcp.servers.local.protocol-versions[0]=2024-11-05")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    ReactAgentProperties properties =
                            context.getBean(ReactAgentProperties.class);
                    assertEquals(false, properties.getMcp().isFailFast());
                    ReactAgentProperties.McpServer server =
                            properties.getMcp().getServers().get("local");
                    assertNotNull(server);
                    assertEquals("streamable-http", server.getTransport());
                    assertEquals("http://localhost:9000/mcp", server.getUrl());
                    assertEquals("Bearer token", server.getHeaders().get("Authorization"));
                    assertEquals(List.of("2024-11-05"), server.getProtocolVersions());
                });
    }

    @Test
    void rejectsUnknownAgentToolAtStartup() {
        contextRunner
                .withPropertyValues(
                        "loongmain.agent.agents.agent-a.tools[0]=unknown-tool")
                .run(context -> assertNotNull(context.getStartupFailure()));
    }

    @Test
    void persistsSessionsInLocalJsonFilesAcrossContexts(@TempDir Path tempDir) {
        String memoryPath = tempDir.toAbsolutePath().toString();
        AtomicReference<String> sessionId = new AtomicReference<>();

        contextRunner
                .withPropertyValues(
                        "loongmain.agent.memory.type=json-file",
                        "loongmain.agent.memory.path=" + memoryPath)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    ReactAgentService service = context.getBean(ReactAgentService.class);
                    ReactAgentChatResponse response = service.chat(new ReactAgentChatRequest(
                            "agent-a", "user-1", null, "JSON 第一句话"));
                    sessionId.set(response.sessionId());
                    try (Stream<Path> files = Files.walk(tempDir)) {
                        assertTrue(files.anyMatch(Files::isRegularFile));
                    }
                });

        assertNotNull(sessionId.get());
        contextRunner
                .withPropertyValues(
                        "loongmain.agent.memory.type=json-file",
                        "loongmain.agent.memory.path=" + memoryPath)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    StubModels models = context.getBean(StubModels.class);
                    ReactAgentService service = context.getBean(ReactAgentService.class);
                    service.chat(new ReactAgentChatRequest(
                            "agent-a", "user-1", sessionId.get(), "JSON 第二句话"));

                    String secondContextText =
                            texts(models.modelA.messageCalls().get(0));
                    assertTrue(secondContextText.contains("JSON 第一句话"));
                    assertTrue(secondContextText.contains("JSON 第二句话"));
                });
    }

    @Test
    void usesCustomAgentStateStoreBean() {
        contextRunner
                .withPropertyValues(
                        "loongmain.agent.memory.type=bean",
                        "loongmain.agent.memory.bean-name=customStateStore")
                .withUserConfiguration(CustomStateStoreConfiguration.class)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    ReactAgentService service = context.getBean(ReactAgentService.class);
                    service.chat(new ReactAgentChatRequest(
                            "agent-a", "user-1", "custom-session", "使用自定义存储"));
                    CountingAgentStateStore store =
                            context.getBean("customStateStore", CountingAgentStateStore.class);
                    assertTrue(store.writeCount() > 0);
                });
    }

    @Test
    void autoRegistersYmlAgentsIntoDynamicSubagentRegistryForHarnessBuilder(@TempDir Path workspace) {
        contextRunner
                .withPropertyValues("loongmain.agent.agents.agent-a.description=负责处理 A 类任务")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    ReactAgentManager manager = context.getBean(ReactAgentManager.class);
                    DynamicSubagentRegistry registry = context.getBean(DynamicSubagentRegistry.class);

                    assertEquals(2, registry.size());
                    assertTrue(registry.contains("agent-a"));
                    assertTrue(registry.contains("agent-b"));
                    assertSame(manager.getAgent("agent-a"), registry.resolve("agent-a"));
                    assertSame(manager.getAgent("agent-b"), registry.resolve("agent-b"));

                    // 依赖方 build HarnessAgent 时只需一行方法引用完成动态注册
                    HarnessAgent.Builder builder = HarnessAgent.builder();
                    registry.bindTo(builder::subagentFactory);
                    List<SubagentEntry> entries = builder.buildSubagentEntries(workspace);

                    SubagentEntry agentA = entries.stream()
                            .filter(entry -> "agent-a".equals(entry.name()))
                            .findFirst()
                            .orElseThrow();
                    SubagentEntry agentB = entries.stream()
                            .filter(entry -> "agent-b".equals(entry.name()))
                            .findFirst()
                            .orElseThrow();

                    // description 优先取 yml 配置；未配置时回退到 agent name
                    assertEquals("负责处理 A 类任务", agentA.description());
                    assertSame(manager.getAgent("agent-a"),
                            agentA.factory().create(RuntimeContext.empty()));
                    assertEquals("Agent B", agentB.description());
                    assertSame(manager.getAgent("agent-b"),
                            agentB.factory().create(RuntimeContext.empty()));
                });
    }

    private static String texts(List<Msg> messages) {
        return messages.stream()
                .filter(message -> message.getRole() != MsgRole.TOOL)
                .map(Msg::getTextContent)
                .filter(text -> text != null && !text.isBlank())
                .collect(Collectors.joining("\n"));
    }

    @Configuration(proxyBeanMethods = false)
    static class StubRouterConfiguration {

        @Bean
        StubModels stubModels() {
            return new StubModels(
                    new StubChatModel("stub-a", "回复 A"),
                    new StubChatModel("stub-b", "回复 B"));
        }

        @Bean
        ChatModelRouter chatModelRouter(StubModels models) {
            return new StubChatModelRouter(
                    Map.of("stub-a", models.modelA(), "stub-b", models.modelB()),
                    models.modelA());
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomStateStoreConfiguration {

        @Bean
        CountingAgentStateStore customStateStore() {
            return new CountingAgentStateStore();
        }
    }

    static class CountingAgentStateStore extends InMemoryAgentStateStore {

        private final AtomicInteger writes = new AtomicInteger();

        @Override
        public void save(String userId, String sessionId, String key, State value) {
            writes.incrementAndGet();
            super.save(userId, sessionId, key, value);
        }

        @Override
        public void save(String userId,
                         String sessionId,
                         String key,
                         List<? extends State> values) {
            writes.incrementAndGet();
            super.save(userId, sessionId, key, values);
        }

        @Override
        public long saveIfVersion(
                String userId, String sessionId, String key, State value, long expectedVersion) {
            writes.incrementAndGet();
            return super.saveIfVersion(userId, sessionId, key, value, expectedVersion);
        }

        int writeCount() {
            return writes.get();
        }
    }

    record StubModels(StubChatModel modelA, StubChatModel modelB) {
    }
}
