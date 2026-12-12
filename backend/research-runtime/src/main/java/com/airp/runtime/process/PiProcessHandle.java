package com.airp.runtime.process;

import com.airp.runtime.rpc.PiRpcClient;

import java.io.BufferedWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 一个 pi 子进程。stdout 和 stderr 各用一条线程读取，避免某一侧把缓冲区写满后把进程卡住。
 */
public final class PiProcessHandle implements AutoCloseable {

    static final int STDOUT_LINE_LIMIT = 8 * 1024 * 1024;
    static final int STDERR_TAIL_LIMIT = 64 * 1024;

    private final Process process;
    private final BufferedWriter stdin;
    private final BlockingQueue<String> stdoutLines = new LinkedBlockingQueue<>();
    private final StringBuilder stderrTail = new StringBuilder();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final Thread stdoutThread;
    private final Thread stderrThread;
    private final long taskId;

    private PiProcessHandle(Process process, long taskId) {
        this.process = process;
        this.taskId = taskId;
        this.stdin = new BufferedWriter(new OutputStreamWriter(process.getOutputStream(), StandardCharsets.UTF_8));
        this.stdoutThread = new Thread(this::readStdout, "airp-pi-stdout-" + taskId);
        this.stderrThread = new Thread(this::readStderr, "airp-pi-stderr-" + taskId);
        this.stdoutThread.setDaemon(true);
        this.stderrThread.setDaemon(true);
        this.stdoutThread.start();
        this.stderrThread.start();
    }

    static PiProcessHandle start(PiProcessConfig config) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(config.command());
        builder.directory(config.workingDirectory().toFile());
        builder.redirectErrorStream(false);
        config.environment().forEach((key, value) -> {
            if (key != null && value != null) {
                builder.environment().put(key, value);
            }
        });
        return new PiProcessHandle(builder.start(), config.taskId());
    }

    public BufferedWriter stdinWriter() {
        return stdin;
    }

    public BlockingQueue<String> stdoutLines() {
        return stdoutLines;
    }

    public long pid() {
        return process.pid();
    }

    public String stderrTail() {
        synchronized (stderrTail) {
            return stderrTail.toString();
        }
    }

    public Integer awaitExit(Duration grace, boolean forceOnTimeout) {
        try {
            if (process.waitFor(Math.max(0, grace.toMillis()), TimeUnit.MILLISECONDS)) {
                return process.exitValue();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        if (!forceOnTimeout) {
            return process.isAlive() ? null : safeExitCode();
        }
        process.destroyForcibly();
        try {
            if (process.waitFor(2, TimeUnit.SECONDS)) {
                return process.exitValue();
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        return process.isAlive() ? null : safeExitCode();
    }

    public void destroyForcibly() {
        process.destroyForcibly();
        closeQuietly();
    }

    @Override
    public void close() {
        closeQuietly();
    }

    private void closeQuietly() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        try {
            stdin.close();
        } catch (IOException ignored) {
            // 子进程可能已经自己关掉管道。
        }
        if (process.isAlive()) {
            process.destroy();
            awaitExit(Duration.ofSeconds(2), true);
        }
        stdoutThread.interrupt();
        stderrThread.interrupt();
    }

    private Integer safeExitCode() {
        try {
            return process.exitValue();
        } catch (IllegalThreadStateException ex) {
            return null;
        }
    }

    private void readStdout() {
        try (InputStream input = process.getInputStream()) {
            ByteArrayOutputStream current = new ByteArrayOutputStream();
            int value;
            while ((value = input.read()) != -1) {
                if (value == '\n') {
                    stdoutLines.offer(current.toString(StandardCharsets.UTF_8));
                    current.reset();
                    continue;
                }
                if (value == '\r') {
                    continue;
                }
                if (current.size() >= STDOUT_LINE_LIMIT) {
                    stdoutLines.offer("\u0000__AIRP_STDOUT_ERROR__stdout 单行超过限制");
                    return;
                }
                current.write(value);
            }
            if (current.size() > 0) {
                stdoutLines.offer(current.toString(StandardCharsets.UTF_8));
            }
        } catch (IOException ex) {
            stdoutLines.offer("\u0000__AIRP_STDOUT_ERROR__stdout 读取失败: " + ex.getMessage());
        } finally {
            stdoutLines.offer(PiRpcClient.EOF);
        }
    }

    private void readStderr() {
        byte[] buffer = new byte[4096];
        try (InputStream input = process.getErrorStream()) {
            int read;
            while ((read = input.read(buffer)) >= 0) {
                appendStderr(buffer, read);
            }
        } catch (IOException ignored) {
            // stderr 结束或进程被杀死时，保留已经读到的尾部即可。
        }
    }

    private void appendStderr(byte[] buffer, int length) {
        synchronized (stderrTail) {
            stderrTail.append(new String(buffer, 0, length, StandardCharsets.UTF_8));
            if (stderrTail.length() > STDERR_TAIL_LIMIT) {
                stderrTail.delete(0, stderrTail.length() - STDERR_TAIL_LIMIT);
            }
        }
    }

    long taskId() {
        return taskId;
    }
}
