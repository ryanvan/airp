package com.airp.task.service;

import com.airp.common.BusinessException;
import com.airp.common.ErrorCode;
import com.airp.model.domain.ResearchProject;
import com.airp.model.domain.ResearchTask;
import com.airp.model.enums.AgentType;
import com.airp.model.enums.ProjectStatus;
import com.airp.model.enums.TaskStatus;
import com.airp.model.repo.AgentExecutionRepository;
import com.airp.model.repo.ResearchProjectRepository;
import com.airp.report.service.ReportQueryService;
import com.airp.task.exec.ResearchTaskScheduler;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TaskServiceTest {

    private final TaskStateManagerTest.MemoryTasks tasks = new TaskStateManagerTest.MemoryTasks();
    private final ResearchTaskScheduler scheduler = mock(ResearchTaskScheduler.class);
    private final TaskCancellationRegistry cancellation = new TaskCancellationRegistry();
    private final ResearchTaskService service = new ResearchTaskService(
            projects(),
            tasks,
            mock(AgentExecutionRepository.class),
            new TaskStateManager(tasks),
            scheduler,
            cancellation,
            new ReportQueryService(mock(AgentExecutionRepository.class)),
            300
    );

    @Test
    void submitQueuesTask() {
        when(scheduler.enqueue(org.mockito.ArgumentMatchers.anyLong())).thenReturn(true);
        ResearchTask task = service.submit(1L, "分析", "看模块结构", AgentType.PROJECT_ANALYST, 300);
        assertEquals(TaskStatus.QUEUED, task.taskStatus());
    }

    @Test
    void rejectedTaskIsFailedInsteadOfQueued() {
        when(scheduler.enqueue(org.mockito.ArgumentMatchers.anyLong())).thenReturn(false);
        BusinessException ex = assertThrows(BusinessException.class,
                () -> service.submit(1L, "分析", "看模块结构", AgentType.PROJECT_ANALYST, 30));
        assertEquals(ErrorCode.POOL_REJECTED, ex.errorCode());
        assertEquals(TaskStatus.FAILED, tasks.findById(1L).orElseThrow().taskStatus());
    }

    @Test
    void cancelQueuedRunningAndTerminalTasks() {
        ResearchTask queued = tasks.insert(task(TaskStatus.QUEUED));
        ResearchTaskService.TaskCancelResult cancelled = service.cancel(queued.id());
        assertEquals(TaskStatus.CANCELLED, cancelled.status());

        ResearchTask running = tasks.insert(task(TaskStatus.RUNNING));
        ResearchTaskService.TaskCancelResult requested = service.cancel(running.id());
        assertEquals(TaskStatus.CANCEL_REQUESTED, requested.status());
        assertEquals(true, cancellation.requested(running.id()));

        ResearchTask done = tasks.insert(task(TaskStatus.SUCCEEDED));
        ResearchTaskService.TaskCancelResult terminal = service.cancel(done.id());
        assertEquals(TaskStatus.SUCCEEDED, terminal.status());
        assertEquals(false, terminal.changed());
        assertEquals("任务已结束，未修改终态", terminal.message());
    }

    private static ResearchProjectRepository projects() {
        ResearchProjectRepository repository = mock(ResearchProjectRepository.class);
        LocalDateTime now = LocalDateTime.now();
        when(repository.findById(1L)).thenReturn(Optional.of(new ResearchProject(
                1L, "演示", "/tmp/demo", "hash", null, ProjectStatus.ACTIVE, now, now, 0, 0)));
        return repository;
    }

    private static ResearchTask task(TaskStatus status) {
        LocalDateTime now = LocalDateTime.now();
        return new ResearchTask(null, 1L, "分析", "问题", status, 0, AgentType.PROJECT_ANALYST,
                30, null, now, null, now, now, 0);
    }
}
