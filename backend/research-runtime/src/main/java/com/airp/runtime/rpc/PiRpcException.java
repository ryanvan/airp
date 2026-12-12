package com.airp.runtime.rpc;

/**
 * pi RPC 调用失败。任务层会把它收敛成 FAILED，而不是继续当成成功。
 */
public class PiRpcException extends RuntimeException {

    public PiRpcException(String message) {
        super(message);
    }

    public PiRpcException(String message, Throwable cause) {
        super(message, cause);
    }
}
