package com.airp.model.enums;

/**
 * 研究任务状态。终态只允许由任务状态管理器写入，禁止在 Controller 或 Mapper 中散落修改。
 */
public enum TaskStatus {
    PENDING,
    QUEUED,
    RUNNING,
    CANCEL_REQUESTED,
    CANCELLED,
    SUCCEEDED,
    FAILED,
    TIMEOUT;

    public boolean terminal() {
        return this == CANCELLED || this == SUCCEEDED || this == FAILED || this == TIMEOUT;
    }
}
