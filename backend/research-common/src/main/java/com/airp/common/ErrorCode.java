package com.airp.common;

/**
 * 对外错误码。HTTP 状态由 Web 层按错误码映射，响应体始终带 code 与 message。
 */
public enum ErrorCode {
    OK(0),
    VALIDATION(40001),
    NOT_FOUND(40401),
    CONFLICT(40901),
    PATH_FORBIDDEN(40301),
    ILLEGAL_STATE(40902),
    POOL_REJECTED(50301),
    CONFIG(50001),
    INTERNAL(50000);

    private final int code;

    ErrorCode(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }
}
