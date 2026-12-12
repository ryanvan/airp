package com.airp.runtime.process;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * 启动参数用数组传递，禁止把用户问题拼进 shell 命令。
 */
public record PiProcessConfig(
        List<String> command,
        Path workingDirectory,
        Map<String, String> environment,
        long taskId,
        Duration startPermitWait
) {
    public PiProcessConfig {
        command = List.copyOf(command);
        environment = Map.copyOf(environment);
    }
}
