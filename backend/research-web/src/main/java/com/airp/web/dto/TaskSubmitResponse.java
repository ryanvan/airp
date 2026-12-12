package com.airp.web.dto;

import com.airp.model.enums.TaskStatus;

public record TaskSubmitResponse(Long taskId, TaskStatus status) {
}
