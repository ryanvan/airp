package com.airp.task.service;

import com.airp.model.domain.ResearchTask;
import com.airp.model.enums.TaskStatus;
import com.airp.model.repo.ResearchTaskRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TaskStateManagerTest {

    @Test
    void rejectsTerminalAndIllegalTransitions() {
        MemoryTasks repository = new MemoryTasks();
        ResearchTask running = repository.insert(sample(TaskStatus.RUNNING));
        TaskStateManager manager = new TaskStateManager(repository);
        assertTrue(manager.transition(running.id(), TaskStatus.RUNNING, TaskStatus.CANCEL_REQUESTED,
                null, false, null, false, null, false));
        assertFalse(manager.transition(running.id(), TaskStatus.CANCEL_REQUESTED, TaskStatus.QUEUED,
                null, false, null, false, null, false));
        assertTrue(manager.transition(running.id(), TaskStatus.CANCEL_REQUESTED, TaskStatus.CANCELLED,
                "用户已取消", true, null, false, LocalDateTime.now(), true));
        assertFalse(manager.transition(running.id(), TaskStatus.CANCELLED, TaskStatus.SUCCEEDED,
                null, false, null, false, null, false));
        assertEquals(TaskStatus.CANCELLED, repository.findById(running.id()).orElseThrow().taskStatus());
        ResearchTask timedOut = repository.insert(sample(TaskStatus.TIMEOUT));
        assertTrue(manager.transition(timedOut.id(), TaskStatus.TIMEOUT, TaskStatus.QUEUED,
                null, true, null, false, null, true));
        assertFalse(manager.transition(running.id(), TaskStatus.CANCELLED, TaskStatus.QUEUED,
                null, false, null, false, null, false));
    }

    @Test
    void onlyOneConcurrentTransitionWins() throws Exception {
        MemoryTasks repository = new MemoryTasks();
        ResearchTask running = repository.insert(sample(TaskStatus.RUNNING));
        TaskStateManager manager = new TaskStateManager(repository);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger wins = new AtomicInteger();
        Thread first = new Thread(() -> compete(manager, running.id(), TaskStatus.SUCCEEDED, start, wins));
        Thread second = new Thread(() -> compete(manager, running.id(), TaskStatus.FAILED, start, wins));
        first.start();
        second.start();
        start.countDown();
        first.join();
        second.join();
        assertEquals(1, wins.get());
        assertTrue(repository.findById(running.id()).orElseThrow().taskStatus().terminal());
    }

    private static void compete(TaskStateManager manager, Long id, TaskStatus target, CountDownLatch start, AtomicInteger wins) {
        try {
            start.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        if (manager.transition(id, TaskStatus.RUNNING, target, null, false, null, false, LocalDateTime.now(), true)) {
            wins.incrementAndGet();
        }
    }

    private static ResearchTask sample(TaskStatus status) {
        LocalDateTime now = LocalDateTime.now();
        return new ResearchTask(null, 1L, "任务", "问题", status, 0,
                com.airp.model.enums.AgentType.PROJECT_ANALYST, 30, null, now, null, now, now, 0);
    }

    static final class MemoryTasks implements ResearchTaskRepository {
        private final java.util.concurrent.ConcurrentHashMap<Long, ResearchTask> rows = new java.util.concurrent.ConcurrentHashMap<>();
        private final java.util.concurrent.atomic.AtomicLong ids = new java.util.concurrent.atomic.AtomicLong();

        @Override
        public ResearchTask insert(ResearchTask task) {
            long id = task.id() == null ? ids.incrementAndGet() : task.id();
            ResearchTask saved = copy(id, task, task.taskStatus(), task.errorMessage(), task.startedAt(), task.completedAt(), task.version());
            rows.put(id, saved);
            return saved;
        }

        @Override
        public Optional<ResearchTask> findById(Long id) {
            return Optional.ofNullable(rows.get(id));
        }

        @Override
        public java.util.List<ResearchTask> page(Long projectId, long offset, long size) {
            return java.util.List.copyOf(rows.values());
        }

        @Override
        public long count(Long projectId) {
            return rows.size();
        }

        @Override
        public void updateTimeout(long id, int timeoutSeconds) {
            ResearchTask current = rows.get(id);
            if (current == null) {
                return;
            }
            rows.put(id, new ResearchTask(id, current.projectId(), current.taskName(), current.taskQuestion(),
                    current.taskStatus(), current.priority(), current.agentType(), timeoutSeconds, current.errorMessage(),
                    current.startedAt(), current.completedAt(), current.createdAt(), LocalDateTime.now(), current.version()));
        }

        @Override
        public synchronized int compareAndSet(Long id, TaskStatus expected, TaskStatus next, String errorMessage,
                                              boolean setError, LocalDateTime startedAt, boolean setStartedAt,
                                              LocalDateTime completedAt, boolean setCompletedAt, LocalDateTime updatedAt) {
            ResearchTask current = rows.get(id);
            if (current == null || current.taskStatus() != expected) {
                return 0;
            }
            rows.put(id, copy(
                    id,
                    current,
                    next,
                    setError ? errorMessage : current.errorMessage(),
                    setStartedAt ? startedAt : current.startedAt(),
                    setCompletedAt ? completedAt : current.completedAt(),
                    current.version() + 1
            ));
            return 1;
        }

        @Override
        public int failUnfinished(String reason, LocalDateTime completedAt) {
            return 0;
        }

        @Override
        public boolean delete(long id) {
            return rows.remove(id) != null;
        }

        private static ResearchTask copy(Long id, ResearchTask task, TaskStatus status, String error,
                                         LocalDateTime startedAt, LocalDateTime completedAt, int version) {
            return new ResearchTask(id, task.projectId(), task.taskName(), task.taskQuestion(), status, task.priority(),
                    task.agentType(), task.timeoutSeconds(), error, startedAt, completedAt, task.createdAt(),
                    LocalDateTime.now(), version);
        }
    }
}
