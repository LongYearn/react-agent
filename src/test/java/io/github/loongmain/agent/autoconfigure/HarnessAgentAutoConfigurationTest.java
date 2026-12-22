package io.github.loongmain.agent.autoconfigure;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.agent.RuntimeContext;
import io.agentscope.core.message.Msg;
import io.agentscope.core.model.Model;
import io.agentscope.core.state.AgentStateStore;
import io.agentscope.harness.agent.HarnessAgent;
import io.github.loongmain.agent.autoconfigure.HarnessAgentAutoConfiguration;
import io.github.loongmain.agent.autoconfigure.ReactAgentAutoConfiguration;
import io.github.loongmain.agent.config.HarnessAgentCustomizer;
import io.github.loongmain.agent.manager.HarnessAgentManager;
import io.github.loongmain.agent.manager.ReactAgentManager;
import io.github.loongmain.agent.memory.ReactAgentStateStoreFactory;
import io.github.loongmain.agent.subagent.DynamicSubagentRegistry;
import io.github.loongmain.agent.support.StubChatModel;
import io.github.loongmain.agent.support.StubChatModelRouter;
import io.github.loongmain.modelrouter.chat.ChatModelRouter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class HarnessAgentAutoConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(
                    ReactAgentAutoConfiguration.class, HarnessAgentAutoConfiguration.class))
            .withUserConfiguration(StubRouterConfiguration.class)
            .withPropertyValues(
                    "loongmain.agent.default-agent=agent-a",
                    "loongmain.agent.agents.agent-a.name=Agent A",
                    "loongmain.agent.agents.agent-a.description=负责处理 A 类任务",
                    "loongmain.agent.agents.agent-a.provider=stub",
                    "loongmain.agent.agents.agent-a.model=stub-a",
                    "loongmain.agent.agents.agent-b.name=Agent B",
                    "loongmain.agent.agents.agent-b.provider=stub",
                    "loongmain.agent.agents.agent-b.model=stub-b");

    @Test
    void createsHarnessAgentFromPropertiesAndBindsYmlAgents(@TempDir Path workspace) {
        contextRunner
                .withPropertyValues(
                        "loongmain.agent.harness.name=主 Agent",
                        "loongmain.agent.harness.agent-id=harness-a",
                        "loongmain.agent.harness.description=负责调度子 Agent",
                        "loongmain.agent.harness.max-iters=7",
                        "loongmain.agent.harness.default-session-id=harness-default",
                        "loongmain.agent.harness.workspace=" + workspace)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    HarnessAgent harness = context.getBean(HarnessAgent.class);
                    HarnessAgentManager manager = context.getBean(HarnessAgentManager.class);
                    assertSame(harness, manager.getAgent());

                    assertEquals("主 Agent", harness.getName());
                    assertEquals("负责调度子 Agent", harness.getDescription());
                    assertEquals(workspace.toAbsolutePath().normalize(),
                            harness.getWorkspaceManager().getWorkspace()
                                    .toAbsolutePath().normalize());
                    assertEquals(7, harness.getMaxIters());
                    assertEquals("harness-default", harness.getDefaultSessionId());
                    assertSame(context.getBean(StubModels.class).modelA(), harness.getModel());

                    ReactAgentManager reactAgentManager =
                            context.getBean(ReactAgentManager.class);
                    assertTrue(harness.getSubagentAgentManager().hasAgent("agent-a"));
                    assertTrue(harness.getSubagentAgentManager().hasAgent("agent-b"));
                    assertSame(reactAgentManager.getAgent("agent-a"),
                            harness.getSubagentAgentManager()
                                    .createAgent("agent-a", RuntimeContext.empty()));
                    assertSame(reactAgentManager.getAgent("agent-b"),
                            harness.getSubagentAgentManager()
                                    .createAgent("agent-b", RuntimeContext.empty()));
                });
    }

    @Test
    void harnessAgentUsesDefaultsWhenPropertiesAreOmitted(@TempDir Path workspace) {
        contextRunner
                .withPropertyValues("loongmain.agent.harness.workspace=" + workspace)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    HarnessAgent harness = context.getBean(HarnessAgent.class);
                    assertEquals("harness-agent", harness.getName());
                    assertEquals("harness-agent", harness.getDescription());
                    assertEquals(10, harness.getMaxIters());
                    assertEquals("default", harness.getDefaultSessionId());
                    assertSame(context.getBean(StubModels.class).modelA(), harness.getModel());
                });
    }

    @Test
    void replacedRegistryEntryIsUsedOnNextSpawn(@TempDir Path workspace) {
        contextRunner
                .withPropertyValues("loongmain.agent.harness.workspace=" + workspace)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    HarnessAgent harness = context.getBean(HarnessAgent.class);
                    DynamicSubagentRegistry registry =
                            context.getBean(DynamicSubagentRegistry.class);
                    io.agentscope.core.agent.Agent replacement =
                            mock(io.agentscope.core.agent.Agent.class);
                    registry.replace("agent-a", replacement);

                    assertSame(replacement, harness.getSubagentAgentManager()
                            .createAgent("agent-a", RuntimeContext.empty()));
                });
    }

    @Test
    void autoBindSubagentsCanBeDisabled(@TempDir Path workspace) {
        contextRunner
                .withPropertyValues(
                        "loongmain.agent.harness.workspace=" + workspace,
                        "loongmain.agent.harness.auto-bind-subagents=false")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    HarnessAgent harness = context.getBean(HarnessAgent.class);
                    assertFalse(harness.getSubagentAgentManager().hasAgent("agent-a"));
                    assertFalse(harness.getSubagentAgentManager().hasAgent("agent-b"));
                    // ReActAgent 本身仍被自动配置
                    assertNotNull(context.getBean(ReactAgentManager.class).getAgent("agent-a"));
                });
    }

    @Test
    void customizersCanAddSubagents(@TempDir Path workspace) {
        contextRunner
                .withUserConfiguration(RecordingCustomizerConfiguration.class)
                .withPropertyValues(
                        "loongmain.agent.harness.agent-id=harness-a",
                        "loongmain.agent.harness.workspace=" + workspace)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    HarnessAgent harness = context.getBean(HarnessAgent.class);
                    assertEquals("harness-a", context.getBean(RecordingCustomizer.class).agentId());

                    assertTrue(harness.getSubagentAgentManager().hasAgent("extra"));
                    assertTrue(harness.getSubagentAgentManager().hasAgent("agent-a"));
                });
    }

    @Test
    void autoConfigurationBacksOffWhenUserDefinesHarnessAgent(@TempDir Path workspace) {
        contextRunner
                .withUserConfiguration(CustomHarnessAgentConfiguration.class)
                .withPropertyValues("loongmain.agent.harness.workspace=" + workspace)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertEquals(1, context.getBeansOfType(HarnessAgent.class).size());
                    HarnessAgent harness = context.getBean(HarnessAgent.class);
                    assertEquals("custom-harness", harness.getName());
                    assertEquals(0, context.getBeansOfType(HarnessAgentManager.class).size());
                    assertNull(harness.getSubagentAgentManager());
                });
    }

    @Test
    void autoConfigurationBacksOffWhenDisabled(@TempDir Path workspace) {
        contextRunner
                .withPropertyValues(
                        "loongmain.agent.harness.workspace=" + workspace,
                        "loongmain.agent.harness.enabled=false")
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertTrue(context.getBeansOfType(HarnessAgent.class).isEmpty());
                    assertTrue(context.getBeansOfType(HarnessAgentManager.class).isEmpty());
                    assertNotNull(context.getBean(ReactAgentManager.class).getAgent("agent-a"));
                });
    }

    @Test
    void autoConfigurationBacksOffWhenHarnessClassIsMissing(@TempDir Path workspace) {
        contextRunner
                .withClassLoader(new FilteredClassLoader(HarnessAgent.class))
                .withPropertyValues("loongmain.agent.harness.workspace=" + workspace)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    assertTrue(context.getBeansOfType(HarnessAgent.class).isEmpty());
                    assertNotNull(context.getBean(ReactAgentManager.class).getAgent("agent-a"));
                });
    }

    @Test
    void closingManagerIsIdempotentAndCreatesStateStoreForHarnessKey(@TempDir Path workspace) {
        contextRunner
                .withUserConfiguration(StateStoreCaptureConfiguration.class)
                .withPropertyValues("loongmain.agent.harness.workspace=" + workspace)
                .run(context -> {
                    assertNull(context.getStartupFailure());
                    StateStoreCaptureConfiguration capture = context.getBean(
                            StateStoreCaptureConfiguration.class);
                    assertEquals("harness:harness-agent", capture.lastKey.get());
                    AgentStateStore stateStore = context.getBean(HarnessAgent.class).getStateStore();
                    assertNotNull(stateStore);

                    HarnessAgentManager manager = context.getBean(HarnessAgentManager.class);
                    manager.close();
                    manager.close();
                });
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

    static class RecordingCustomizer implements HarnessAgentCustomizer {

        private final String agentId;
        private final AtomicReference<String> seenAgentId = new AtomicReference<>();

        RecordingCustomizer(String agentId) {
            this.agentId = agentId;
        }

        @Override
        public void customize(String id, HarnessAgent.Builder builder) {
            seenAgentId.set(id);
            builder.subagentFactory("extra", "额外能力",
                    name -> mock(io.agentscope.core.agent.Agent.class));
        }

        String agentId() {
            return seenAgentId.get();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class RecordingCustomizerConfiguration {

        @Bean
        RecordingCustomizer recordingCustomizer() {
            return new RecordingCustomizer("harness-a");
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class CustomHarnessAgentConfiguration {

        @Bean(destroyMethod = "")
        HarnessAgent myHarnessAgent(
                @org.springframework.beans.factory.annotation.Value(
                        "${loongmain.agent.harness.workspace}") String workspace) {
            return HarnessAgent.builder()
                    .name("custom-harness")
                    .workspace(workspace)
                    .stateStore(new io.agentscope.core.state.InMemoryAgentStateStore())
                    .build();
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class StateStoreCaptureConfiguration {

        final AtomicReference<String> lastKey = new AtomicReference<>();

        @Bean
        ReactAgentStateStoreFactory captureStateStoreFactory() {
            return agentKey -> {
                lastKey.set(agentKey);
                return new io.agentscope.core.state.InMemoryAgentStateStore();
            };
        }
    }
}
