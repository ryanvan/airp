package com.airp.task.service;

import com.airp.common.BusinessException;
import com.airp.common.ErrorCode;
import com.airp.model.domain.ResearchProject;
import com.airp.model.domain.ResearchTask;
import com.airp.model.domain.WorkflowStep;
import com.airp.model.enums.AgentType;
import com.airp.model.enums.ProjectStatus;
import com.airp.model.enums.TaskStatus;
import com.airp.model.repo.AgentExecutionRepository;
import com.airp.model.repo.ArchitectureRunRepository;
import com.airp.model.repo.ResearchProjectRepository;
import com.airp.report.service.ReportQueryService;
import com.airp.task.exec.ResearchTaskScheduler;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TaskServiceTest {

    private final TaskStateManagerTest.MemoryTasks tasks = new TaskStateManagerTest.MemoryTasks();
    private final ResearchTaskScheduler scheduler = mock(ResearchTaskScheduler.class);
    private final TaskCancellationRegistry cancellation = new TaskCancellationRegistry();
    private final ArchitectureRunRepository architectureRuns = mock(ArchitectureRunRepository.class);
    private final AgentExecutionRepository executions = mock(AgentExecutionRepository.class);
    private final ResearchTaskService service = new ResearchTaskService(
            projects(),
            tasks,
            executions,
            new TaskStateManager(tasks),
            scheduler,
            cancellation,
            new ReportQueryService(mock(AgentExecutionRepository.class)),
            architectureRuns,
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
        assertTrue(cancellation.requested(running.id()));

        ResearchTask done = tasks.insert(task(TaskStatus.SUCCEEDED));
        ResearchTaskService.TaskCancelResult terminal = service.cancel(done.id());
        assertEquals(TaskStatus.SUCCEEDED, terminal.status());
        assertFalse(terminal.changed());
        assertEquals("任务已结束，未修改终态", terminal.message());
    }

    @Test
    void resumeContinuesFromUnsuccessfulRoles() {
        when(scheduler.enqueue(org.mockito.ArgumentMatchers.anyLong())).thenReturn(true);
        ResearchTask timedOut = tasks.insert(task(TaskStatus.TIMEOUT));
        when(architectureRuns.isArchitecture(timedOut.id())).thenReturn(true);
        when(architectureRuns.steps(timedOut.id())).thenReturn(List.of(
                new WorkflowStep(AgentType.PROJECT_ANALYST, 1, "SUCCEEDED", null, null, null, null),
                new WorkflowStep(AgentType.ARCHITECTURE_REVIEWER, 2, "TIMEOUT", null, "任务执行超时", null, null)
        ));
        ResearchTask resumed = service.resume(timedOut.id(), 900);
        assertEquals(TaskStatus.QUEUED, resumed.taskStatus());
        assertEquals(900, resumed.timeoutSeconds());
        verify(architectureRuns).reopenIncomplete(timedOut.id());
    }

    @Test
    void deleteRemovesFinishedTaskAndKeepsRunningTask() {
        ResearchTask done = tasks.insert(task(TaskStatus.SUCCEEDED));
        service.delete(done.id());
        assertTrue(tasks.findById(done.id()).isEmpty());
        verify(architectureRuns).deleteRun(done.id());
        verify(executions).deleteByTaskId(done.id());

        ResearchTask running = tasks.insert(task(TaskStatus.RUNNING));
        BusinessException ex = assertThrows(BusinessException.class, () -> service.delete(running.id()));
        assertEquals(ErrorCode.ILLEGAL_STATE, ex.errorCode());
        assertEquals(TaskStatus.RUNNING, tasks.findById(running.id()).orElseThrow().taskStatus());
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
