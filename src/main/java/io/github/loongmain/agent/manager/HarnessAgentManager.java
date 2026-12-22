package io.github.loongmain.agent.manager;

import io.agentscope.harness.agent.HarnessAgent;

/**
 * 管理由自动配置创建的 HarnessAgent。
 */
public interface HarnessAgentManager extends AutoCloseable {

    /**
     * 获取自动配置创建的 HarnessAgent。
     */
    HarnessAgent getAgent();

    /**
     * 关闭 HarnessAgent 及其资源。
     */
    @Override
    void close();
}
