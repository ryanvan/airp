package com.airp.model.domain;

import com.airp.model.enums.ExecutionStatus;

import java.time.LocalDateTime;

public record AgentExecution(
        Long id,
        Long taskId,
        Long agentId,
        String executionId,
        Long processId,
        String sessionId,
        ExecutionStatus executionStatus,
        String inputContent,
        String outputContent,
        String errorMessage,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        Long durationMs,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
