package com.airp.runtime.process;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PiProcessManagerTest {

    private PiProcessManager manager;

    @AfterEach
    void tearDown() {
        if (manager != null) {
            manager.close();
        }
    }

    @Test
    void drainsStderrWithoutBlockingStdout(@TempDir Path dir) throws Exception {
        manager = new PiProcessManager(1);
        Path executable = wrapper(dir);
        PiProcessHandle handle = manager.start(new PiProcessConfig(
                java.util.List.of(executable.toString(), "--mode", "rpc"),
                dir,
                Map.of("MOCK_PI_MODE", "stderr-exit"),
                1,
                Duration.ofSeconds(2)
        ));
        long deadline = System.nanoTime() + Duration.ofSeconds(8).toNanos();
        String line = null;
        while (System.nanoTime() < deadline && line == null) {
            line = handle.stdoutLines().poll(200, TimeUnit.MILLISECONDS);
        }
        Integer exit = handle.awaitExit(Duration.ofSeconds(5), true);
        assertTrue(line.contains("agent_start"));
        assertEquals(0, exit);
        assertTrue(handle.stderrTail().length() <= PiProcessHandle.STDERR_TAIL_LIMIT);
        assertFalse(handle.stderrTail().isEmpty());
    }

    @Test
    void destroyKillsHungProcess(@TempDir Path dir) throws Exception {
        manager = new PiProcessManager(1);
        Path executable = wrapper(dir);
        PiProcessHandle handle = manager.start(new PiProcessConfig(
                java.util.List.of(executable.toString(), "--mode", "rpc"),
                dir,
                Map.of("MOCK_PI_MODE", "hang"),
                2,
                Duration.ofSeconds(2)
        ));
        assertNotNull(handle.stdoutLines().poll(3, TimeUnit.SECONDS));
        long pid = handle.pid();
        manager.release(handle);
        assertFalse(ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false));
    }

    private static Path wrapper(Path dir) throws Exception {
        Path script = dir.resolve("mock_pi.py");
        try (InputStream input = PiProcessManagerTest.class.getResourceAsStream("/mock_pi.py")) {
            Files.copy(input, script);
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
