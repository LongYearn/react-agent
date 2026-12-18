package io.github.loongmain.agent;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.state.AgentStateStore;
import io.agentscope.core.tool.Toolkit;

/**
 * 一个已经创建好的 agent 及其需要管理的资源。
 */
record LoongAgentInstance(
        String agentKey,
        LoongAgentProperties.AgentConfig config,
        ReActAgent agent,
        Toolkit sourceToolkit,
        AgentStateStore stateStore) {
}
