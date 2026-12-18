package com.airp.runtime.executor;

import com.airp.model.enums.ExecutionStatus;
import com.airp.runtime.process.PiProcessManager;
import com.airp.runtime.process.PiRuntimeSettings;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PiAgentExecutorTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private PiProcessManager manager;

    @AfterEach
    void tearDown() {
        if (manager != null) {
            manager.close();
        }
    }

    @Test
    void keepsFinalTextAndIgnoresDeltas(@TempDir Path dir) throws Exception {
        AgentExecutionResult result = execute(dir, "ok", Duration.ofSeconds(10), new AtomicBoolean(false));
        assertEquals(ExecutionStatus.SUCCEEDED, result.status());
        assertEquals("最终结论", result.outputContent());
        assertFalse(result.outputContent().contains("中间"));
        assertEquals("mock-session", result.sessionId());
        assertEquals(0, result.processExitCode());
    }

    @Test
    void reportsAuthConfigError(@TempDir Path dir) throws Exception {
        AgentExecutionResult result = execute(dir, "error", Duration.ofSeconds(10), new AtomicBoolean(false));
        assertEquals(ExecutionStatus.FAILED, result.status());
        assertTrue(result.errorMessage().contains("配置错误"));
    }

    @Test
    void failsOnIllegalJson(@TempDir Path dir) throws Exception {
        AgentExecutionResult result = execute(dir, "bad-json", Duration.ofSeconds(10), new AtomicBoolean(false));
        assertEquals(ExecutionStatus.FAILED, result.status());
        assertTrue(result.errorMessage().contains("格式错误") || result.errorMessage().contains("非法 JSON"));
    }

    @Test
    void failsWhenStdoutClosesEarly(@TempDir Path dir) throws Exception {
        AgentExecutionResult result = execute(dir, "close-stdout", Duration.ofSeconds(10), new AtomicBoolean(false));
        assertEquals(ExecutionStatus.FAILED, result.status());
        assertTrue(result.errorMessage().contains("stdout"));
    }

    @Test
    void survivesStderrFlood(@TempDir Path dir) throws Exception {
        AgentExecutionResult result = execute(dir, "stderr-flood", Duration.ofSeconds(10), new AtomicBoolean(false));
        assertEquals(ExecutionStatus.SUCCEEDED, result.status());
        assertEquals("最终结论", result.outputContent());
    }

    @Test
    void failsOnNonZeroExit(@TempDir Path dir) throws Exception {
        AgentExecutionResult result = execute(dir, "nonzero", Duration.ofSeconds(10), new AtomicBoolean(false));
        assertEquals(ExecutionStatus.FAILED, result.status());
    }

    @Test
    void timesOutAndKillsHungProcess(@TempDir Path dir) throws Exception {
        AgentExecutionResult result = execute(dir, "hang", Duration.ofSeconds(1), new AtomicBoolean(false));
        assertEquals(ExecutionStatus.TIMEOUT, result.status());
        assertTrue(result.errorMessage().contains("超时"));
    }

    @Test
    void cancelSendsAbort(@TempDir Path dir) throws Exception {
        AtomicBoolean cancel = new AtomicBoolean(false);
        Thread canceller = new Thread(() -> {
            try {
                Thread.sleep(400);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            cancel.set(true);
        });
        canceller.start();
        AgentExecutionResult result = execute(dir, "cancel", Duration.ofSeconds(10), cancel);
        canceller.join(2000);
        assertEquals(ExecutionStatus.CANCELLED, result.status());
    }

    @Test
    void missingExecutableFails(@TempDir Path dir) {
        manager = new PiProcessManager(1);
        PiAgentExecutor executor = executor(dir.resolve("missing-pi").toString());
        AgentExecutionResult result = executor.execute(context(dir, Map.of(), Duration.ofSeconds(5), new AtomicBoolean(false)));
        assertEquals(ExecutionStatus.FAILED, result.status());
        assertTrue(result.errorMessage().contains("不存在"));
    }

    @Test
    void dotenvApiKeyIsForwardedToMiniMax(@TempDir Path dir) throws Exception {
        Path executable = dir.resolve("pi");
        Path seen = dir.resolve("seen-key");
        Files.writeString(executable, """
                #!/bin/sh
                if [ "$1" = "--version" ]; then
                  echo "pi 0.9.0 (test)"
                  exit 0
                fi
                printf '%s' "$MINIMAX_CN_API_KEY" > seen-key
                exit 0
                """);
        assertTrue(executable.toFile().setExecutable(true));
        manager = new PiProcessManager(1);
        PiAgentExecutor executor = new PiAgentExecutor(manager, new PiRuntimeSettings(
                "0.9.0", executable.toString(), 1, Duration.ofSeconds(1), true,
                "minimax-cn", "MiniMax-M3", true), mapper, "from-dotenv");
        AgentExecutionResult result = executor.execute(context(dir, Map.of(), Duration.ofSeconds(5), new AtomicBoolean(false)));
        assertNotNull(result.processId());
        String seenKey = Files.readString(seen);
        String inherited = System.getenv("MINIMAX_CN_API_KEY");
        if (inherited == null || inherited.isBlank()) {
            assertEquals("from-dotenv", seenKey);
        } else {
            assertEquals(inherited, seenKey);
        }
    }

    @Test
    void versionMismatchFails(@TempDir Path dir) throws Exception {
        Path executable = dir.resolve("pi");
        Files.writeString(executable, """
                #!/bin/sh
                echo "pi 9.9.9 (wrong)"
                exit 0
                """);
        assertTrue(executable.toFile().setExecutable(true));
        manager = new PiProcessManager(1);
        AgentExecutionResult result = executor(executable.toString())
                .execute(context(dir, Map.of(), Duration.ofSeconds(5), new AtomicBoolean(false)));
        assertEquals(ExecutionStatus.FAILED, result.status());
        assertTrue(result.errorMessage().contains("版本"));
    }

    private AgentExecutionResult execute(Path dir, String mode, Duration timeout, AtomicBoolean cancel) throws Exception {
        Path executable = wrapper(dir);
        manager = new PiProcessManager(2);
        return executor(executable.toString()).execute(context(dir, Map.of("MOCK_PI_MODE", mode), timeout, cancel));
    }

    private PiAgentExecutor executor(String executable) {
        return new PiAgentExecutor(manager, new PiRuntimeSettings(
                "0.9.0", executable, 2, Duration.ofSeconds(1), true, "", "", false), mapper);
    }

    private static AgentExecutionContext context(Path dir, Map<String, String> env, Duration timeout, AtomicBoolean cancel) {
        return new AgentExecutionContext(
                "exec-1", 7, "研究问题", "只读", null, null, dir, timeout, cancel::get, env, null);
    }

    private static Path wrapper(Path dir) throws Exception {
        Path script = dir.resolve("mock_pi.py");
        try (InputStream input = PiAgentExecutorTest.class.getResourceAsStream("/mock_pi.py")) {
          if (input != null) {
            Files.copy(input, script);
          }
        }
        Path wrapper = dir.resolve("pi");
        Files.writeString(wrapper, "#!/bin/sh\n"
                + "if [ \"$1\" = \"--version\" ]; then\n"
                + "  printf '%s\\n' \"pi 0.9.0 (mock)\"\n"
                + "  exit 0\n"
                + "fi\n"
                + "exec python3 \"" + script + "\" \"$@\"\n");
        assertTrue(wrapper.toFile().setExecutable(true));
        return wrapper;
    }
}
