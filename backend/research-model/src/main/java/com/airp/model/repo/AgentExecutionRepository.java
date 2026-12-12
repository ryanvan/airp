package com.airp.model.repo;

import com.airp.model.domain.AgentExecution;
import com.airp.model.enums.ExecutionStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AgentExecutionRepository {

    AgentExecution insert(AgentExecution execution);

    Optional<AgentExecution> findByExecutionId(String executionId);

    List<AgentExecution> findByTaskId(Long taskId);

    int updateResult(String executionId,
                     ExecutionStatus expected,
                     ExecutionStatus next,
                     String outputContent,
                     String errorMessage,
                     Long processId,
                     String sessionId,
                     LocalDateTime startedAt,
                     LocalDateTime completedAt,
                     Long durationMs,
                     LocalDateTime updatedAt);

    int failUnfinished(String reason, LocalDateTime completedAt);
}
