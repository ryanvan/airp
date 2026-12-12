package com.airp.model.domain;

import com.airp.model.enums.AgentType;

import java.time.LocalDateTime;

public record ResearchAgent(
        Long id,
        String agentCode,
        String agentName,
        AgentType agentType,
        String systemPrompt,
        String modelProvider,
        String modelName,
        boolean enabled,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
