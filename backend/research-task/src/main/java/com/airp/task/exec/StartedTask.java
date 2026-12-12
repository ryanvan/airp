package com.airp.task.exec;

import com.airp.model.domain.ResearchAgent;
import com.airp.model.domain.ResearchProject;
import com.airp.model.domain.ResearchTask;

import java.time.LocalDateTime;

public record StartedTask(
        ResearchTask task,
        ResearchProject project,
        ResearchAgent agent,
        String executionId,
        LocalDateTime startedAt
) {
}
