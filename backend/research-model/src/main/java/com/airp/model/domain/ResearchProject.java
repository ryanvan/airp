package com.airp.model.domain;

import com.airp.model.enums.ProjectStatus;

import java.time.LocalDateTime;

public record ResearchProject(
        Long id,
        String projectName,
        String projectPath,
        String pathHash,
        String projectDescription,
        ProjectStatus projectStatus,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        int deleted,
        int version
) {
}
