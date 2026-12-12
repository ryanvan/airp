package com.airp.task.service;

import com.airp.model.enums.TaskStatus;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * 任务状态只允许按这张表迁移。终态不能再被改写。
 */
public final class TaskStatusPolicy {

    private static final Map<TaskStatus, Set<TaskStatus>> EDGES = new EnumMap<>(TaskStatus.class);

    static {
        EDGES.put(TaskStatus.PENDING, EnumSet.of(TaskStatus.QUEUED, TaskStatus.RUNNING, TaskStatus.CANCELLED, TaskStatus.FAILED));
        EDGES.put(TaskStatus.QUEUED, EnumSet.of(TaskStatus.RUNNING, TaskStatus.CANCELLED, TaskStatus.FAILED));
        EDGES.put(TaskStatus.RUNNING, EnumSet.of(
                TaskStatus.CANCEL_REQUESTED, TaskStatus.CANCELLED, TaskStatus.SUCCEEDED, TaskStatus.FAILED, TaskStatus.TIMEOUT));
        EDGES.put(TaskStatus.CANCEL_REQUESTED, EnumSet.of(
                TaskStatus.CANCELLED, TaskStatus.FAILED, TaskStatus.TIMEOUT, TaskStatus.SUCCEEDED));
    }

    private TaskStatusPolicy() {
    }

    public static boolean canTransit(TaskStatus from, TaskStatus to) {
        if (from == null || to == null || from.terminal()) {
            return false;
        }
        return EDGES.getOrDefault(from, Set.of()).contains(to);
    }
}
