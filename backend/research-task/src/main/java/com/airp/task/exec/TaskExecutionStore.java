package com.airp.task.exec;

import com.airp.model.domain.AgentExecution;
import com.airp.model.domain.ResearchAgent;
import com.airp.model.domain.ResearchProject;
import com.airp.model.domain.ResearchTask;
import com.airp.model.enums.ExecutionStatus;
import com.airp.model.enums.TaskStatus;
import com.airp.model.repo.AgentExecutionRepository;
import com.airp.model.repo.ResearchAgentRepository;
import com.airp.model.repo.ResearchProjectRepository;
import com.airp.model.repo.ResearchTaskRepository;
import com.airp.runtime.executor.AgentExecutionResult;
import com.airp.task.service.TaskCancellationRegistry;
import com.airp.task.service.TaskStateManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * 执行前后的短事务。等待 pi 的时间不能放进这些方法里。
 * @author ryanvan
 */
@Service
public class TaskExecutionStore {

    private final ResearchTaskRepository tasks;
    private final ResearchProjectRepository projects;
    private final ResearchAgentRepository agents;
    private final AgentExecutionRepository executions;
    private final TaskStateManager stateManager;
    private final TaskCancellationRegistry cancellationRegistry;

    public TaskExecutionStore(ResearchTaskRepository tasks,
                              ResearchProjectRepository projects,
                              ResearchAgentRepository agents,
                              AgentExecutionRepository executions,
                              TaskStateManager stateManager,
                              TaskCancellationRegistry cancellationRegistry) {
        this.tasks = tasks;
        this.projects = projects;
        this.agents = agents;
        this.executions = executions;
        this.stateManager = stateManager;
        this.cancellationRegistry = cancellationRegistry;
    }

    @Transactional
    public Optional<StartedTask> begin(long taskId) {
        ResearchTask task = tasks.findById(taskId).orElse(null);
        if (task == null || task.taskStatus().terminal()) {
            return Optional.empty();
        }
        LocalDateTime now = LocalDateTime.now();
        if (cancellationRegistry.requested(taskId)
                && (task.taskStatus() == TaskStatus.PENDING || task.taskStatus() == TaskStatus.QUEUED)) {
            stateManager.transition(taskId, task.taskStatus(), TaskStatus.CANCELLED,
                    "用户已取消", true, null, false, now, true);
            return Optional.empty();
        }
        if (task.taskStatus() != TaskStatus.PENDING && task.taskStatus() != TaskStatus.QUEUED) {
            return Optional.empty();
        }
        ResearchProject project = projects.findById(task.projectId()).orElse(null);
        if (project == null) {
            stateManager.transition(taskId, task.taskStatus(), TaskStatus.FAILED,
                    "项目不存在或已删除", true, null, false, now, true);
            return Optional.empty();
        }
        ResearchAgent agent = agents.findEnabledByType(task.agentType()).orElse(null);
        if (agent == null) {
            stateManager.transition(taskId, task.taskStatus(), TaskStatus.FAILED,
                    "未找到启用的 Agent: " + task.agentType(), true, null, false, now, true);
            return Optional.empty();
        }
        String executionId = UUID.randomUUID().toString();
        executions.insert(new AgentExecution(
                null,
                task.id(),
                agent.id(),
                executionId,
                null,
                null,
                ExecutionStatus.PENDING,
                task.taskQuestion(),
                null,
                null,
                null,
                null,
                null,
                now,
                now
        ));
        boolean running = stateManager.transition(taskId, task.taskStatus(), TaskStatus.RUNNING,
                null, false, now, true, null, false);
        if (!running) {
            ResearchTask current = tasks.findById(taskId).orElse(task);
            ExecutionStatus end = current.taskStatus() == TaskStatus.CANCELLED
                    || current.taskStatus() == TaskStatus.CANCEL_REQUESTED
                    ? ExecutionStatus.CANCELLED
                    : ExecutionStatus.FAILED;
            executions.updateResult(executionId, ExecutionStatus.PENDING, end, null,
                    "任务状态已变化，取消本次执行", null, null, null, now, 0L, now);
            return Optional.empty();
        }
        executions.updateResult(executionId, ExecutionStatus.PENDING, ExecutionStatus.RUNNING,
                null, null, null, null, now, null, null, now);
        return Optional.of(new StartedTask(task, project, agent, executionId, now));
    }

    @Transactional
    public Optional<StartedTask> beginArchitecture(long taskId) {
        ResearchTask task = tasks.findById(taskId).orElse(null);
        if (task == null || task.taskStatus().terminal()) {
            return Optional.empty();
        }
        LocalDateTime now = LocalDateTime.now();
        if (cancellationRegistry.requested(taskId)
                && (task.taskStatus() == TaskStatus.PENDING || task.taskStatus() == TaskStatus.QUEUED)) {
            stateManager.transition(taskId, task.taskStatus(), TaskStatus.CANCELLED,
                    "用户已取消", true, null, false, now, true);
            return Optional.empty();
        }
        if (task.taskStatus() != TaskStatus.PENDING && task.taskStatus() != TaskStatus.QUEUED) {
            return Optional.empty();
        }
        ResearchProject project = projects.findById(task.projectId()).orElse(null);
        if (project == null) {
            stateManager.transition(taskId, task.taskStatus(), TaskStatus.FAILED,
                    "项目不存在或已删除", true, null, false, now, true);
            return Optional.empty();
        }
        boolean running = stateManager.transition(taskId, task.taskStatus(), TaskStatus.RUNNING,
                null, false, now, true, null, false);
        if (!running) {
            return Optional.empty();
        }
        return Optional.of(new StartedTask(tasks.findById(taskId).orElse(task), project, null, null, now));
    }

    @Transactional
    public String openStep(StartedTask started, com.airp.model.domain.ResearchAgent agent) {
        LocalDateTime now = LocalDateTime.now();
        String executionId = UUID.randomUUID().toString();
        executions.insert(new com.airp.model.domain.AgentExecution(
                null,
                started.task().id(),
                agent.id(),
                executionId,
                null,
                null,
                ExecutionStatus.RUNNING,
                started.task().taskQuestion(),
                null,
                null,
                now,
                null,
                null,
                now,
                now
        ));
        return executionId;
    }

    @Transactional
    public void finishStepExecution(String executionId, AgentExecutionResult result) {
        LocalDateTime now = LocalDateTime.now();
        int updated = executions.updateResult(
                executionId,
                ExecutionStatus.RUNNING,
                result.status(),
                result.outputContent(),
                result.errorMessage(),
                result.processId(),
                result.sessionId(),
                result.startedAt() == null ? now : result.startedAt(),
                result.completedAt() == null ? now : result.completedAt(),
                result.durationMs(),
                now
        );
        if (updated != 1) {
            throw new IllegalStateException("执行记录保存失败");
        }
    }

    @Transactional
    public void finishArchitecture(long taskId, TaskStatus target, String errorMessage) {
        ResearchTask current = tasks.findById(taskId).orElse(null);
        if (current == null || current.taskStatus().terminal()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        TaskStatus next = target;
        if (current.taskStatus() == TaskStatus.CANCEL_REQUESTED && next == TaskStatus.SUCCEEDED) {
            next = TaskStatus.CANCELLED;
        }
        stateManager.transition(taskId, current.taskStatus(), next, errorMessage, errorMessage != null,
                null, false, now, true);
    }

    @Transactional
    public void finish(StartedTask started, AgentExecutionResult result) {
        LocalDateTime now = LocalDateTime.now();
        ExecutionStatus executionStatus = result.status();
        int updated = executions.updateResult(
                started.executionId(),
                ExecutionStatus.RUNNING,
                executionStatus,
                result.outputContent(),
                result.errorMessage(),
                result.processId(),
                result.sessionId(),
                result.startedAt() == null ? started.startedAt() : result.startedAt(),
                result.completedAt() == null ? now : result.completedAt(),
                result.durationMs(),
                now
        );
        if (updated != 1) {
            throw new IllegalStateException("执行记录保存失败，不能把任务记为成功");
        }
        ResearchTask current = tasks.findById(started.task().id()).orElseThrow();
        if (current.taskStatus().terminal()) {
            return;
        }
        TaskStatus target = TaskStatus.valueOf(executionStatus.name());
        boolean changed = stateManager.transition(
                current.id(),
                current.taskStatus(),
                target,
                result.errorMessage(),
                result.errorMessage() != null,
                null,
                false,
                result.completedAt() == null ? now : result.completedAt(),
                true
        );
        if (!changed) {
            throw new IllegalStateException("任务状态未能收敛到 " + target);
        }
    }
}
