package com.airp.common;

/**
 * 可预期的业务失败。调用方应把它收敛成明确的 API 错误或任务终态，而不是当成未知故障。
 */
public class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    public BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    public int httpStatus() {
        return switch (errorCode) {
            case VALIDATION -> 400;
            case NOT_FOUND -> 404;
            case PATH_FORBIDDEN -> 403;
            case CONFLICT, ILLEGAL_STATE -> 409;
            case POOL_REJECTED -> 503;
            default -> 500;
        };
    }
}
