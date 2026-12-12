package com.airp.runtime.executor;

import com.airp.model.enums.ExecutionStatus;

import java.time.LocalDateTime;

public record AgentExecutionResult(
        String executionId,
        Long taskId,
        ExecutionStatus status,
        String outputContent,
        String errorMessage,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        long durationMs,
        Integer processExitCode,
        Long processId,
        String sessionId
) {
}
