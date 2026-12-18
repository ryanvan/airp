package com.airp.model.repo;

import com.airp.model.domain.AgentExecution;
import com.airp.model.enums.ExecutionStatus;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @author ryanvan
 */
public interface AgentExecutionRepository {

    AgentExecution insert(AgentExecution execution);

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

    /**
     * 删除该任务下的全部执行记录。任务还没有执行记录时什么都不做，不算失败，
     * 所以不返回受影响行数，避免调用方误把它当成错误信号。
     */
    void deleteByTaskId(long taskId);
}
