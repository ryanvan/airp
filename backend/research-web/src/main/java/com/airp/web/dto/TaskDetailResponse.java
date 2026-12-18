package com.airp.web.dto;

import com.airp.model.enums.ExecutionStatus;
import com.airp.model.enums.TaskStatus;

import java.time.LocalDateTime;
import java.util.List;

public record TaskDetailResponse(
        Long taskId,
        Long projectId,
        String taskName,
        String question,
        TaskStatus status,
        LocalDateTime createdAt,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        List<ExecutionView> executions,
        String finalResult,
        String errorMessage,
        Integer timeoutSeconds
) {
    public record ExecutionView(
            Long id,
            String executionId,
            ExecutionStatus status,
            String inputContent,
            String outputContent,
            String errorMessage,
            LocalDateTime startedAt,
            LocalDateTime completedAt,
            Long durationMs,
            Long processId,
            String sessionId
    ) {
    }
}
