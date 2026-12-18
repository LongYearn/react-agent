package io.github.loongmain.agent.tool;

/**
 * React Agent 工具调用异常。
 */
public class ReactAgentToolException extends RuntimeException {

    public ReactAgentToolException(String message) {
        super(message);
    }

    public ReactAgentToolException(String message, Throwable cause) {
        super(message, cause);
    }
}
