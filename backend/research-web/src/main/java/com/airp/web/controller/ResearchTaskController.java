package com.airp.web.controller;

import com.airp.common.ApiResponse;
import com.airp.common.PageResult;
import com.airp.model.domain.AgentExecution;
import com.airp.model.enums.ResearchWorkflow;
import com.airp.model.domain.ResearchTask;
import com.airp.model.domain.TaskResultView;
import com.airp.task.service.ResearchTaskService;
import com.airp.web.dto.TaskDetailResponse;
import com.airp.web.dto.TaskResumeRequest;
import com.airp.web.dto.WorkflowStepResponse;
import com.airp.web.dto.TaskSubmitRequest;
import com.airp.web.dto.TaskSubmitResponse;
import com.airp.web.dto.TaskSummaryResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * @author ryanvan
 */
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
    public ApiResponse<TaskSubmitResponse> submit(
            @io.swagger.v3.oas.annotations.parameters.RequestBody(
                    description = "projectId 是已登记项目的编号。代理阅读的是该项目登记的目录。",
                    required = true,
                    content = @Content(
                            mediaType = "application/json",
                            schema = @Schema(implementation = TaskSubmitRequest.class),
                            examples = @ExampleObject(
                                    name = "阅读仓库入口",
                                    value = """
                                            {
                                              "projectId": 1,
                                              "taskName": "阅读入口",
                                              "question": "这个仓库的入口在哪里",
                                              "agentType": "PROJECT_ANALYST",
                                              "timeoutSeconds": 300
                                            }
                                            """
                            )
                    )
            )
            @Valid @RequestBody TaskSubmitRequest request) {
        ResearchTask task = request.workflow() == ResearchWorkflow.ARCHITECTURE
                ? taskService.submitArchitecture(request.projectId(), request.taskName(), request.question(), request.timeoutSeconds())
                : taskService.submit(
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
    public ApiResponse<PageResult<TaskSummaryResponse>> list(@RequestParam(required = false) Long projectId,
                                                             @RequestParam(defaultValue = "1") long page,
                                                             @RequestParam(defaultValue = "20") long size) {
        PageResult<ResearchTask> result = taskService.list(projectId, page, size);
        return ApiResponse.ok("查询成功", PageResult.of(
                result.total(),
                result.page(),
                result.size(),
                result.records().stream()
                        .map(task -> new TaskSummaryResponse(
                                task.id(),
                                task.projectId(),
                                task.taskName(),
                                task.taskQuestion(),
                                task.taskStatus(),
                                task.timeoutSeconds(),
                                task.createdAt(),
                                task.startedAt(),
                                task.completedAt(),
                                task.errorMessage()))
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
                task.errorMessage(),
                task.timeoutSeconds()
        ));
    }

    @Operation(summary = "查询工作流步骤")
    @GetMapping("/{id}/steps")
    public ApiResponse<List<WorkflowStepResponse>> steps(@PathVariable long id) {
        return ApiResponse.ok("查询成功", taskService.steps(id).stream()
                .map(step -> new WorkflowStepResponse(
                        step.agentType(),
                        step.group(),
                        step.status(),
                        step.executionId(),
                        step.errorMessage(),
                        step.startedAt(),
                        step.completedAt()))
                .toList());
    }

    @Operation(summary = "查询产物列表")
    @GetMapping("/{id}/artifacts")
    public ApiResponse<List<String>> artifacts(@PathVariable long id) {
        return ApiResponse.ok("查询成功", taskService.artifactNames(id));
    }

    @Operation(summary = "查询产物正文")
    @GetMapping("/{id}/artifacts/{name:.+}")
    public ApiResponse<String> artifact(@PathVariable long id, @PathVariable String name) {
        return ApiResponse.ok("查询成功", taskService.artifact(id, name));
    }

    @Operation(summary = "从尚未成功的角色继续")
    @PostMapping("/{id}/resume")
    public ApiResponse<TaskSubmitResponse> resume(@PathVariable long id,
                                                  @RequestBody(required = false) TaskResumeRequest request) {
        ResearchTask task = taskService.resume(id, request == null ? null : request.timeoutSeconds());
        return ApiResponse.ok("将从尚未成功的角色继续", new TaskSubmitResponse(task.id(), task.taskStatus()));
    }

    @Operation(summary = "删除已结束的任务")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        taskService.delete(id);
        return ApiResponse.ok("任务已删除", null);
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
                execution.inputContent(),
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
