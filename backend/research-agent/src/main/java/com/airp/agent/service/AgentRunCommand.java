package com.airp.agent.service;

import com.airp.runtime.executor.AgentExecutionContext;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

public record AgentRunCommand(
        String executionId,
        long taskId,
        String question,
        String systemPrompt,
        String provider,
        String model,
        Path projectPath,
        Duration timeout,
        BooleanSupplier cancellation,
        Map<String, String> environment,
        List<String> tools,
        Map<String, String> priorArtifacts
) {
    public AgentExecutionContext toContext(Path workingDirectory) {
        return new AgentExecutionContext(
                executionId,
                taskId,
                question,
                systemPrompt,
                provider,
                model,
                workingDirectory,
                timeout,
                cancellation,
                environment,
                tools
        );
    }
}
