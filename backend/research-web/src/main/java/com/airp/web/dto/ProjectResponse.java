package com.airp.web.dto;

import com.airp.model.enums.ProjectStatus;

import java.time.LocalDateTime;

public record ProjectResponse(
        Long id,
        String projectName,
        String projectPath,
        String projectDescription,
        ProjectStatus projectStatus,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
