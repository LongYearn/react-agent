package io.github.loongmain.agent.subagent;

import io.agentscope.core.agent.Agent;

/**
 * 子 Agent 提供者：每次子 agent 被 spawn / 调用时，由框架回调本接口，返回本次要使用的
 * {@link Agent}。
 *
 * <p>回调只按 {@code agent_id}（即注册时的名称）解析：agentscope-harness 的
 * {@code SubagentFactory} 只接收该名称对应的 {@code String}，不提供父会话的
 * {@code RuntimeContext}。因此本接口不参与按 userId / 租户的条件路由；如需区分上下文，
 * 请在业务侧用不同的 agent key 分别注册。</p>
 *
 * <p>每次 spawn 都会重新解析，因此配合 {@link DynamicSubagentRegistry#replace(String, Agent)}
 * 即可实现运行时热替换——下一次 spawn 自动使用新绑定的实例。</p>
 */
@FunctionalInterface
public interface SubagentProvider {

    /**
     * 根据名称解析出本次要使用的子 Agent。
     *
     * @param agentName 注册时使用的子 agent 名称（即 agent_spawn 的 agent_id）
     * @return 真实执行任务的子 Agent（通常是一个 ReActAgent / HarnessAgent）
     */
    Agent resolve(String agentName);
}
