package com.airp.runtime.executor;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

/**
 * 一次 Agent 执行的输入。workingDirectory 必须是临时快照，不能是用户的原始项目目录。
 */
public record AgentExecutionContext(
        String executionId,
        long taskId,
        String question,
        String systemPrompt,
        String provider,
        String model,
        Path workingDirectory,
        Duration timeout,
        BooleanSupplier cancellation,
        Map<String, String> environment,
        List<String> tools
) {
    public AgentExecutionContext {
        environment = environment == null ? Map.of() : Map.copyOf(environment);
        tools = tools == null ? List.of() : List.copyOf(tools);
        if (cancellation == null) {
            cancellation = () -> false;
        }
    }
}
