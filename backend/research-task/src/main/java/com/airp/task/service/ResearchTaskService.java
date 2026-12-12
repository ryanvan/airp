package com.airp.task.service;

import com.airp.common.BusinessException;
import com.airp.common.ErrorCode;
import com.airp.common.PageQuery;
import com.airp.common.PageResult;
import com.airp.model.domain.AgentExecution;
import com.airp.model.domain.ResearchProject;
import com.airp.model.domain.ResearchTask;
import com.airp.model.domain.TaskResultView;
import com.airp.model.enums.AgentType;
import com.airp.model.enums.TaskStatus;
import com.airp.model.repo.AgentExecutionRepository;
import com.airp.model.repo.ResearchProjectRepository;
import com.airp.model.repo.ResearchTaskRepository;
import com.airp.report.service.ReportQueryService;
import com.airp.task.exec.ResearchTaskScheduler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class ResearchTaskService {

    private final ResearchProjectRepository projects;
    private final ResearchTaskRepository tasks;
    private final AgentExecutionRepository executions;
    private final TaskStateManager stateManager;
    private final ResearchTaskScheduler scheduler;
    private final TaskCancellationRegistry cancellationRegistry;
    private final ReportQueryService reports;
    private final int defaultTimeoutSeconds;

    public ResearchTaskService(ResearchProjectRepository projects,
                               ResearchTaskRepository tasks,
                               AgentExecutionRepository executions,
                               TaskStateManager stateManager,
                               ResearchTaskScheduler scheduler,
                               TaskCancellationRegistry cancellationRegistry,
                               ReportQueryService reports,
                               @Value("${airp.task.default-timeout-seconds:300}") int defaultTimeoutSeconds) {
        this.projects = projects;
        this.tasks = tasks;
        this.executions = executions;
        this.stateManager = stateManager;
        this.scheduler = scheduler;
        this.cancellationRegistry = cancellationRegistry;
        this.reports = reports;
        this.defaultTimeoutSeconds = defaultTimeoutSeconds;
    }

    public ResearchTask submit(Long projectId, String taskName, String question, AgentType agentType, Integer timeoutSeconds) {
        if (projectId == null) {
            throw new BusinessException(ErrorCode.VALIDATION, "项目 ID 不能为空");
        }
        ResearchProject project = projects.findById(projectId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "项目不存在"));
        if (taskName == null || taskName.isBlank() || taskName.trim().length() > 128) {
            throw new BusinessException(ErrorCode.VALIDATION, "任务名称不能为空且不能超过 128 个字符");
        }
        if (question == null || question.isBlank()) {
            throw new BusinessException(ErrorCode.VALIDATION, "研究问题不能为空");
        }
        if (agentType == null) {
            throw new BusinessException(ErrorCode.VALIDATION, "Agent 类型不能为空");
        }
        int timeout = timeoutSeconds == null ? defaultTimeoutSeconds : timeoutSeconds;
        if (timeout < 1 || timeout > 3600) {
            throw new BusinessException(ErrorCode.VALIDATION, "超时时间必须在 1 到 3600 秒之间");
        }
        LocalDateTime now = LocalDateTime.now();
        ResearchTask saved = tasks.insert(new ResearchTask(
                null,
                project.id(),
                taskName.trim(),
                question.trim(),
                TaskStatus.PENDING,
                0,
                agentType,
                timeout,
                null,
                null,
                null,
                now,
                now,
                0
        ));
        if (!scheduler.enqueue(saved.id())) {
            stateManager.transition(saved.id(), TaskStatus.PENDING, TaskStatus.FAILED,
                    "线程池已满，任务被拒绝", true, null, false, LocalDateTime.now(), true);
            throw new BusinessException(ErrorCode.POOL_REJECTED, "线程池已满，任务未被接受");
        }
        stateManager.transition(saved.id(), TaskStatus.PENDING, TaskStatus.QUEUED,
                null, false, null, false, null, false);
        return tasks.findById(saved.id()).orElse(saved);
    }

    public ResearchTask get(long id) {
        return tasks.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));
    }

    public PageResult<ResearchTask> list(Long projectId, long page, long size) {
        PageQuery query = new PageQuery(page, size);
        return PageResult.of(tasks.count(projectId), query.page(), query.size(), tasks.page(projectId, query.offset(), query.size()));
    }

    public List<AgentExecution> executions(long taskId) {
        get(taskId);
        return executions.findByTaskId(taskId);
    }

    public Optional<TaskResultView> latestResult(long taskId) {
        return reports.latest(taskId);
    }

    public TaskCancelResult cancel(long id) {
        ResearchTask task = get(id);
        if (task.taskStatus().terminal()) {
            return new TaskCancelResult(id, task.taskStatus(), "任务已结束，未修改终态", false);
        }
        if (task.taskStatus() == TaskStatus.CANCEL_REQUESTED) {
            return new TaskCancelResult(id, TaskStatus.CANCEL_REQUESTED, "已请求取消正在运行的任务", false);
        }
        if (task.taskStatus() == TaskStatus.PENDING || task.taskStatus() == TaskStatus.QUEUED) {
            scheduler.cancelQueued(id);
            boolean changed = stateManager.transition(id, task.taskStatus(), TaskStatus.CANCELLED,
                    "用户已取消", true, null, false, LocalDateTime.now(), true);
            if (changed) {
                return new TaskCancelResult(id, TaskStatus.CANCELLED, "任务已取消", true);
            }
            task = get(id);
        }
        if (task.taskStatus() == TaskStatus.RUNNING) {
            stateManager.transition(id, TaskStatus.RUNNING, TaskStatus.CANCEL_REQUESTED,
                    null, false, null, false, null, false);
            cancellationRegistry.request(id);
            return new TaskCancelResult(id, TaskStatus.CANCEL_REQUESTED, "已请求取消正在运行的任务", true);
        }
        if (task.taskStatus().terminal()) {
            return new TaskCancelResult(id, task.taskStatus(), "任务已结束，未修改终态", false);
        }
        cancellationRegistry.request(id);
        return new TaskCancelResult(id, task.taskStatus(), "已请求取消正在运行的任务", false);
    }

    public record TaskCancelResult(long taskId, TaskStatus status, String message, boolean changed) {
    }
}
