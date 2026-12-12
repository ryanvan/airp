package com.airp.model.domain;

import com.airp.model.enums.AgentType;
import com.airp.model.enums.TaskStatus;

import java.time.LocalDateTime;

public record ResearchTask(
        Long id,
        Long projectId,
        String taskName,
        String taskQuestion,
        TaskStatus taskStatus,
        int priority,
        AgentType agentType,
        int timeoutSeconds,
        String errorMessage,
        LocalDateTime startedAt,
        LocalDateTime completedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        int version
) {
}
