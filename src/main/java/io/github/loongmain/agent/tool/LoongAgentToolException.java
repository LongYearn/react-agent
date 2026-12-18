package io.github.loongmain.agent.tool;

/**
 * Loong Agent 工具调用异常。
 */
public class LoongAgentToolException extends RuntimeException {

    public LoongAgentToolException(String message) {
        super(message);
    }

    public LoongAgentToolException(String message, Throwable cause) {
        super(message, cause);
    }
}
