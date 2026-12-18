package com.airp.model.repo;

import com.airp.model.domain.ResearchTask;
import com.airp.model.enums.TaskStatus;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * @author ryanvan
 */
public interface ResearchTaskRepository {

    ResearchTask insert(ResearchTask task);

    Optional<ResearchTask> findById(Long id);

    List<ResearchTask> page(Long projectId, long offset, long size);

    long count(Long projectId);

    void updateTimeout(long id, int timeoutSeconds);

    /**
     * 按期望状态做条件更新。返回受影响行数，0 表示状态已被其他线程改掉。
     */
    int compareAndSet(Long id,
                      TaskStatus expected,
                      TaskStatus next,
                      String errorMessage,
                      boolean setError,
                      LocalDateTime startedAt,
                      boolean setStartedAt,
                      LocalDateTime completedAt,
                      boolean setCompletedAt,
                      LocalDateTime updatedAt);

    /**
     * 启动恢复专用：把进程内已经丢失的未完成任务一次性标成失败。
     */
    int failUnfinished(String reason, LocalDateTime completedAt);

    boolean delete(long id);
}
