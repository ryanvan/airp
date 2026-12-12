package com.airp.runtime.process;

import java.time.Duration;

/**
 * pi 运行时配置。密钥不放在这里，pi 继续使用它自己的环境变量或用户配置。
 */
public record PiRuntimeSettings(
        String version,
        String executable,
        int maxProcesses,
        Duration abortGrace,
        boolean noTools,
        String provider,
        String model,
        boolean requireApiKey
) {
}
