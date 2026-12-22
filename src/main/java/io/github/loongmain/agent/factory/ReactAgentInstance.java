package io.github.loongmain.agent.factory;

import io.agentscope.core.ReActAgent;
import io.agentscope.core.state.AgentStateStore;
import io.agentscope.core.tool.Toolkit;
import io.github.loongmain.agent.config.ReactAgentProperties;

/**
 * 一个已经创建好的 agent 及其需要管理的资源。
 */
public record ReactAgentInstance(
        String agentKey,
        ReactAgentProperties.AgentConfig config,
        ReActAgent agent,
        Toolkit sourceToolkit,
        AgentStateStore stateStore) {
}
