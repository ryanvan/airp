package com.airp.task.service;

import com.airp.model.enums.TaskStatus;
import com.airp.model.repo.ResearchTaskRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 所有正常状态变化都经过这里，再用数据库条件更新防止并发覆盖。
 */
@Service
public class TaskStateManager {

    private final ResearchTaskRepository tasks;

    public TaskStateManager(ResearchTaskRepository tasks) {
        this.tasks = tasks;
    }

    public boolean transition(Long id,
                              TaskStatus from,
                              TaskStatus to,
                              String errorMessage,
                              boolean setError,
                              LocalDateTime startedAt,
                              boolean setStartedAt,
                              LocalDateTime completedAt,
                              boolean setCompletedAt) {
        if (!TaskStatusPolicy.canTransit(from, to)) {
            return false;
        }
        return tasks.compareAndSet(
                id,
                from,
                to,
                errorMessage,
                setError,
                startedAt,
                setStartedAt,
                completedAt,
                setCompletedAt,
                LocalDateTime.now()
        ) == 1;
    }
}
