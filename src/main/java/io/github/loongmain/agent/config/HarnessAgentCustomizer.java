package io.github.loongmain.agent.config;

import io.agentscope.harness.agent.HarnessAgent;

/**
 * 在 HarnessAgent 构建完成前定制其 {@link HarnessAgent.Builder}。
 *
 * <p>实现该接口并声明为 Spring Bean，自动配置会在构建 HarnessAgent 前按
 * {@code @Order} / {@code Ordered} 顺序调用。可用于追加工具、配置子 Agent 等。
 * 由于 harness 是可选依赖，本接口仅在 classpath 上存在 {@code agentscope-harness}
 * 时可用。
 */
@FunctionalInterface
public interface HarnessAgentCustomizer {

    /**
     * 定制 builder。
     *
     * @param agentId HarnessAgent 的 agent id
     * @param builder HarnessAgent 构建器
     */
    void customize(String agentId, HarnessAgent.Builder builder);
}
