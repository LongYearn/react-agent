package io.github.loongmain.agent.subagent;

import io.agentscope.core.agent.Agent;

import java.util.function.Function;

/**
 * 子 Agent 绑定回调：由使用方提供，负责把注册表中的条目接入主 Agent 的构建器。
 *
 * <p>本接口刻意不引用任何 HarnessAgent 类型，使核心库只依赖 {@code agentscope-core}。
 * 使用方在自己的项目里通常只需一行方法引用：</p>
 *
 * <pre>{@code
 * registry.bindTo(harnessAgentBuilder::subagentFactory);
 * }</pre>
 *
 * <p>因为 {@code HarnessAgent.Builder.subagentFactory(String, String, Function<String, Agent>)}
 * 的签名与本接口的 {@link #bind(String, String, Function)} 一致，方法引用可直接适配。</p>
 */
@FunctionalInterface
public interface SubagentBinder {

    /**
     * 把一个子 Agent 的名称、描述和工厂注册到主 Agent 构建器。
     *
     * @param name        子 agent 名称（agent_spawn 的 agent_id）
     * @param description 描述（供主 agent 选择子 agent 时参考）
     * @param factory     工厂：入参为 agent 名称，返回实际参与执行的 {@link Agent}
     */
    void bind(String name, String description, Function<String, Agent> factory);
}
