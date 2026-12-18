package io.github.loongmain.agent;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.message.Msg;
import io.agentscope.core.message.MsgRole;
import io.agentscope.core.model.ToolSchema;
import io.github.loongmain.modelrouter.chat.ChatModelRouter;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LoongAgentAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(LoongAgentAutoConfiguration.class))
            .withUserConfiguration(StubRouterConfiguration.class)
            .withPropertyValues(
                    "loong-agent.default-agent=agent-a",
                    "loong-agent.request-timeout=10s",
                    "loong-agent.agents.agent-a.name=Agent A",
                    "loong-agent.agents.agent-a.provider=stub",
                    "loong-agent.agents.agent-a.model=stub-a",
                    "loong-agent.agents.agent-a.sys-prompt=你是 Agent A",
                    "loong-agent.agents.agent-a.tools[0]=web-search",
                    "loong-agent.agents.agent-a.tools[1]=weather",
                    "loong-agent.agents.agent-b.name=Agent B",
                    "loong-agent.agents.agent-b.provider=stub",
                    "loong-agent.agents.agent-b.model=stub-b",
                    "loong-agent.agents.agent-b.sys-prompt=你是 Agent B",
                    "loong-agent.agents.agent-b.tools[0]=weather");

    @Test
    void createsMultipleAgentsWithIndependentContextsAndSelectedTools() {
        contextRunner.run(context -> {
            assertNull(context.getStartupFailure());
            StubModels models = context.getBean(StubModels.class);
            LoongAgentManager manager = context.getBean(LoongAgentManager.class);
            LoongAgentService service = context.getBean(LoongAgentService.class);

            assertEquals(List.of("agent-a", "agent-b"), List.copyOf(manager.agentKeys()));
            assertEquals("agent-a", manager.defaultAgentKey());
            assertEquals(2, manager.agentKeys().size());

            ReActAgent agentA = manager.getAgent("agent-a");
            ReActAgent agentB = manager.getAgent("agent-b");
            assertNotNull(agentA);
            assertNotNull(agentB);
            assertNotSame(agentA, agentB);
            assertThrows(IllegalArgumentException.class, () -> manager.getAgent("missing"));

            LoongAgentChatResponse firstA = service.chat(new LoongAgentChatRequest(
                    "agent-a", "user-1", null, "A 的第一句话"));
            assertNotNull(firstA.sessionId());
            assertEquals("agent-a", firstA.agentKey());
            assertEquals("回复 A", firstA.reply());

            LoongAgentChatResponse firstB = service.chat(new LoongAgentChatRequest(
                    "agent-b", "user-1", firstA.sessionId(), "B 的第一句话"));
            assertEquals("agent-b", firstB.agentKey());
            assertEquals("回复 B", firstB.reply());

            // Agent B 必须看不到 Agent A 的会话内容，即使 userId/sessionId 相同。
            String bFirst = texts(models.modelB.messageCalls().get(0));
            assertTrue(bFirst.contains("你是 Agent B"));
            assertTrue(bFirst.contains("B 的第一句话"));
            assertFalse(bFirst.contains("A 的第一句话"));

            service.chat(new LoongAgentChatRequest(
                    "agent-b", "user-1", firstA.sessionId(), "B 的第二句话"));
            String bSecond = texts(models.modelB.messageCalls().get(1));
            assertTrue(bSecond.contains("B 的第一句话"));
            assertTrue(bSecond.contains("B 的第二句话"));

            service.chat(new LoongAgentChatRequest(
                    "agent-a", "user-1", firstA.sessionId(), "A 的第二句话"));
            String aSecond = texts(models.modelA.messageCalls().get(1));
            assertTrue(aSecond.contains("你是 Agent A"));
            assertTrue(aSecond.contains("A 的第一句话"));
            assertTrue(aSecond.contains("A 的第二句话"));
            assertFalse(aSecond.contains("B 的第一句话"));

            LoongAgentChatResponse defaultResponse = service.chat(
                    new LoongAgentChatRequest(null, "user-2", null, "默认 Agent"));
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
            service.chat(new LoongAgentChatRequest(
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
                        "loong-agent.mcp.enabled=false",
                        "loong-agent.mcp.fail-fast=false",
                        "loong-agent.mcp.servers.local.transport=streamable-http",
                        "loong-agent.mcp.servers.local.url=http://localhost:9000/mcp",
                        "loong-agent.mcp.servers.local.headers.Authorization=Bearer token",
                        "loong-agent.mcp.servers.local.protocol-versions[0]=2024-11-05")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    LoongAgentProperties properties =
                            context.getBean(LoongAgentProperties.class);
                    assertEquals(false, properties.getMcp().isFailFast());
                    LoongAgentProperties.McpServer server =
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
                        "loong-agent.agents.agent-a.tools[0]=unknown-tool")
                .run(context -> assertNotNull(context.getStartupFailure()));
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

    record StubModels(StubChatModel modelA, StubChatModel modelB) {
    }
}
