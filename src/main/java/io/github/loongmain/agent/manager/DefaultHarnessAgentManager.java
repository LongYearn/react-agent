package io.github.loongmain.agent.manager;

import io.agentscope.harness.agent.HarnessAgent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * {@link HarnessAgentManager} 默认实现。
 */
public final class DefaultHarnessAgentManager implements HarnessAgentManager {

    private static final Logger log = LoggerFactory.getLogger(DefaultHarnessAgentManager.class);

    private final HarnessAgent agent;
    private final AtomicBoolean closed = new AtomicBoolean(false);

    public DefaultHarnessAgentManager(HarnessAgent agent) {
        this.agent = agent;
    }

    @Override
    public HarnessAgent getAgent() {
        return agent;
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        try {
            agent.close();
        } catch (RuntimeException ex) {
            log.warn("关闭 HarnessAgent 时出现异常", ex);
        }
    }
}
