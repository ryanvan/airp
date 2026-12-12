package com.airp.web.controller;

import com.airp.common.ApiResponse;
import com.airp.common.PageResult;
import com.airp.model.domain.ResearchProject;
import com.airp.project.service.ProjectService;
import com.airp.web.dto.ProjectCreateRequest;
import com.airp.web.dto.ProjectResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "研究项目")
@RestController
@RequestMapping("/api/projects")
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @Operation(summary = "创建项目")
    @PostMapping
    public ApiResponse<ProjectResponse> create(@Valid @RequestBody ProjectCreateRequest request) {
        return ApiResponse.ok("项目已创建", toResponse(projectService.create(
                request.projectName(), request.projectPath(), request.projectDescription())));
    }

    @Operation(summary = "分页查询项目")
    @GetMapping
    public ApiResponse<PageResult<ProjectResponse>> list(@RequestParam(defaultValue = "1") long page,
                                                         @RequestParam(defaultValue = "20") long size) {
        PageResult<ResearchProject> result = projectService.list(page, size);
        return ApiResponse.ok("查询成功", PageResult.of(
                result.total(),
                result.page(),
                result.size(),
                result.records().stream().map(this::toResponse).toList()
        ));
    }

    @Operation(summary = "查询项目")
    @GetMapping("/{id}")
    public ApiResponse<ProjectResponse> get(@PathVariable long id) {
        return ApiResponse.ok("查询成功", toResponse(projectService.get(id)));
    }

    @Operation(summary = "更新项目")
    @PutMapping("/{id}")
    public ApiResponse<ProjectResponse> update(@PathVariable long id, @Valid @RequestBody ProjectCreateRequest request) {
        return ApiResponse.ok("项目已更新", toResponse(projectService.update(
                id, request.projectName(), request.projectPath(), request.projectDescription())));
    }

    @Operation(summary = "删除项目")
    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable long id) {
        projectService.delete(id);
        return ApiResponse.ok("项目已删除", null);
    }

    private ProjectResponse toResponse(ResearchProject project) {
        return new ProjectResponse(
                project.id(),
                project.projectName(),
                project.projectPath(),
                project.projectDescription(),
                project.projectStatus(),
                project.createdAt(),
                project.updatedAt()
        );
    }
}
