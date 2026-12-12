package com.airp.runtime.process;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/**
 * 读取 `pi --version`，并与配置里锁定的版本比对。版本不一致时拒绝执行。
 */
public final class PiVersionProbe {

    private PiVersionProbe() {
    }

    public static String read(Path executable) {
        try {
            Process process = new ProcessBuilder(executable.toString(), "--version")
                    .redirectErrorStream(true)
                    .start();
            boolean finished = process.waitFor(10, TimeUnit.SECONDS);
            String output = new String(process.getInputStream().readAllBytes());
            if (!finished) {
                process.destroyForcibly();
                return "";
            }
            return output;
        } catch (IOException ex) {
            return "";
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return "";
        }
    }

    public static boolean matches(String output, String expectedVersion) {
        if (output == null || expectedVersion == null || expectedVersion.isBlank()) {
            return false;
        }
        return output.contains("pi " + expectedVersion + " ")
                || output.contains("pi " + expectedVersion + "(");
    }

    public static Path resolveExecutable(String configured) {
        Path path = Path.of(configured);
        if (path.isAbsolute() || Files.isExecutable(path)) {
            return path.isAbsolute() ? path : path.toAbsolutePath();
        }
        String pathEnv = System.getenv("PATH");
        if (pathEnv == null) {
            return path;
        }
        for (String directory : pathEnv.split(java.io.File.pathSeparator)) {
            if (directory.isBlank()) {
                continue;
            }
            Path candidate = Path.of(directory).resolve(configured);
            if (Files.isExecutable(candidate)) {
                return candidate;
            }
        }
        return path;
    }
}
