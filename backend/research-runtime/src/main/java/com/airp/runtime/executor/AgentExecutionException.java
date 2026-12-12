package com.airp.runtime.executor;

/**
 * 执行器内部无法收敛成结果时才抛出。正常的协议、超时和进程失败都返回结果对象。
 */
public class AgentExecutionException extends RuntimeException {

    public AgentExecutionException(String message) {
        super(message);
    }

    public AgentExecutionException(String message, Throwable cause) {
        super(message, cause);
    }
}
