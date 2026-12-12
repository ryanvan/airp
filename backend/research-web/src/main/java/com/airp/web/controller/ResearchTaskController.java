package com.airp.web.controller;

import com.airp.common.ApiResponse;
import com.airp.common.PageResult;
import com.airp.model.domain.AgentExecution;
import com.airp.model.domain.ResearchTask;
import com.airp.model.domain.TaskResultView;
import com.airp.task.service.ResearchTaskService;
import com.airp.web.dto.TaskDetailResponse;
import com.airp.web.dto.TaskSubmitRequest;
import com.airp.web.dto.TaskSubmitResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "研究任务")
@RestController
@RequestMapping("/api/research/tasks")
public class ResearchTaskController {

    private final ResearchTaskService taskService;

    public ResearchTaskController(ResearchTaskService taskService) {
        this.taskService = taskService;
    }

    @Operation(summary = "提交研究任务")
    @PostMapping
    public ApiResponse<TaskSubmitResponse> submit(@Valid @RequestBody TaskSubmitRequest request) {
        ResearchTask task = taskService.submit(
                request.projectId(),
                request.taskName(),
                request.question(),
                request.agentType(),
                request.timeoutSeconds()
        );
        return ApiResponse.ok("任务已提交", new TaskSubmitResponse(task.id(), task.taskStatus()));
    }

    @Operation(summary = "分页查询任务")
    @GetMapping
    public ApiResponse<PageResult<TaskSubmitResponse>> list(@RequestParam(required = false) Long projectId,
                                                            @RequestParam(defaultValue = "1") long page,
                                                            @RequestParam(defaultValue = "20") long size) {
        PageResult<ResearchTask> result = taskService.list(projectId, page, size);
        return ApiResponse.ok("查询成功", PageResult.of(
                result.total(),
                result.page(),
                result.size(),
                result.records().stream()
                        .map(task -> new TaskSubmitResponse(task.id(), task.taskStatus()))
                        .toList()
        ));
    }

    @Operation(summary = "查询任务详情")
    @GetMapping("/{id}")
    public ApiResponse<TaskDetailResponse> get(@PathVariable long id) {
        ResearchTask task = taskService.get(id);
        List<TaskDetailResponse.ExecutionView> executions = taskService.executions(id).stream()
                .map(this::toView)
                .toList();
        TaskResultView latest = taskService.latestResult(id).orElse(null);
        return ApiResponse.ok("查询成功", new TaskDetailResponse(
                task.id(),
                task.projectId(),
                task.taskName(),
                task.taskQuestion(),
                task.taskStatus(),
                task.createdAt(),
                task.startedAt(),
                task.completedAt(),
                executions,
                latest == null ? null : latest.finalOutput(),
                task.errorMessage()
        ));
    }

    @Operation(summary = "取消任务")
    @PostMapping("/{id}/cancel")
    public ApiResponse<TaskSubmitResponse> cancel(@PathVariable long id) {
        ResearchTaskService.TaskCancelResult result = taskService.cancel(id);
        return ApiResponse.ok(result.message(), new TaskSubmitResponse(result.taskId(), result.status()));
    }

    private TaskDetailResponse.ExecutionView toView(AgentExecution execution) {
        return new TaskDetailResponse.ExecutionView(
                execution.id(),
                execution.executionId(),
                execution.executionStatus(),
                execution.outputContent(),
                execution.errorMessage(),
                execution.startedAt(),
                execution.completedAt(),
                execution.durationMs(),
                execution.processId(),
                execution.sessionId()
        );
    }
}
