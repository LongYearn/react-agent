package io.github.loongmain.agent.memory;

import io.agentscope.core.state.InMemoryAgentStateStore;
import io.agentscope.core.state.State;
import io.github.loongmain.agent.memory.NamespacedAgentStateStore;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NamespacedAgentStateStoreTest {

    @Test
    void isolatesAgentsSharingTheSameBackingStore() {
        InMemoryAgentStateStore backing = new InMemoryAgentStateStore();
        NamespacedAgentStateStore agentA =
                new NamespacedAgentStateStore("agent-a", backing);
        NamespacedAgentStateStore agentB =
                new NamespacedAgentStateStore("agent-b", backing);

        TestState stateA = new TestState("A");
        TestState stateB = new TestState("B");
        agentA.save("user-1", "session-1", "agent_state", stateA);
        agentB.save("user-1", "session-1", "agent_state", stateB);

        assertEquals(stateA, agentA.get(
                "user-1", "session-1", "agent_state", TestState.class).orElseThrow());
        assertEquals(stateB, agentB.get(
                "user-1", "session-1", "agent_state", TestState.class).orElseThrow());
        assertTrue(agentA.exists("user-1", "session-1"));
        assertEquals(Set.of("session-1"), agentA.listSessionIds("user-1"));

        agentA.delete("user-1", "session-1");
        assertFalse(agentA.exists("user-1", "session-1"));
        assertTrue(agentB.exists("user-1", "session-1"));
    }

    @Test
    void isolatesAnonymousSessionsAndDifferentUsers() {
        InMemoryAgentStateStore backing = new InMemoryAgentStateStore();
        NamespacedAgentStateStore agentA =
                new NamespacedAgentStateStore("agent-a", backing);
        NamespacedAgentStateStore agentB =
                new NamespacedAgentStateStore("agent-b", backing);

        TestState anonymousA = new TestState("anon-A");
        TestState anonymousB = new TestState("anon-B");
        agentA.save(null, "anonymous-session", "agent_state", anonymousA);
        agentB.save(null, "anonymous-session", "agent_state", anonymousB);
        agentA.save("user-1", "session-1", "agent_state", new TestState("user-1"));
        agentA.save("user-2", "session-1", "agent_state", new TestState("user-2"));

        assertEquals(anonymousA, agentA.get(
                null, "anonymous-session", "agent_state", TestState.class).orElseThrow());
        assertEquals(anonymousB, agentB.get(
                null, "anonymous-session", "agent_state", TestState.class).orElseThrow());
        assertEquals("user-1", agentA.get(
                        "user-1", "session-1", "agent_state", TestState.class)
                .orElseThrow().value());
        assertEquals("user-2", agentA.get(
                        "user-2", "session-1", "agent_state", TestState.class)
                .orElseThrow().value());
    }

    private record TestState(String value) implements State {
    }
}
