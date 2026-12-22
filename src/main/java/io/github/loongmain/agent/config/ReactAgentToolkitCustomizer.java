package io.github.loongmain.agent.config;

import io.agentscope.core.tool.Toolkit;

/**
 * 在 ReActAgent 创建前向某个 agent 的 Toolkit 追加自定义工具。
 *
 * <p>实现该接口并声明为 Spring Bean，自动配置会在构建每个 ReActAgent 前调用。
 */
@FunctionalInterface
public interface ReactAgentToolkitCustomizer {

    void customize(String agentKey, Toolkit toolkit);
}
