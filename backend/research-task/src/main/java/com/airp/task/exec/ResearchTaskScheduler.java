package com.airp.task.exec;

import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 有界队列。拒绝时返回 false，调用方必须把任务写成失败，不能留在 QUEUED。
 */
@Service
public class ResearchTaskScheduler {

    private final ThreadPoolExecutor pool;
    private final ResearchTaskRunner runner;
    private final ConcurrentMap<Long, Future<?>> futures = new ConcurrentHashMap<>();

    public ResearchTaskScheduler(ThreadPoolExecutor pool, ResearchTaskRunner runner) {
        this.pool = pool;
        this.runner = runner;
    }

    public boolean enqueue(long taskId) {
        try {
            Future<?> future = pool.submit(() -> {
                try {
                    runner.run(taskId);
                } finally {
                    futures.remove(taskId);
                }
            });
            futures.put(taskId, future);
            return true;
        } catch (RejectedExecutionException ex) {
            return false;
        }
    }

    public boolean cancelQueued(long taskId) {
        Future<?> future = futures.remove(taskId);
        return future != null && future.cancel(false);
    }
}
