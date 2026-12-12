package com.airp.task.service;

import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 把取消从 HTTP 线程传到正在运行的 Agent。register 不会把已经置位的取消清掉。
 */
@Component
public class TaskCancellationRegistry {

    private final ConcurrentMap<Long, AtomicBoolean> flags = new ConcurrentHashMap<>();

    public void register(long taskId) {
        flags.computeIfAbsent(taskId, id -> new AtomicBoolean(false));
    }

    public void request(long taskId) {
        flags.computeIfAbsent(taskId, id -> new AtomicBoolean(false)).set(true);
    }

    public boolean requested(long taskId) {
        AtomicBoolean flag = flags.get(taskId);
        return flag != null && flag.get();
    }

    public void clear(long taskId) {
        flags.remove(taskId);
    }
}
