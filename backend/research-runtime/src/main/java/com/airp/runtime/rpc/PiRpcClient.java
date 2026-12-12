package com.airp.runtime.rpc;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.Writer;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * 一条连接对应一个 pi 进程。stdout 由独立泵线程解析，调用方只等待自己的请求 ID。
 */
public final class PiRpcClient implements AutoCloseable {

    public static final String EOF = "\u0000__AIRP_STDOUT_EOF__";

    private final Writer stdin;
    private final BlockingQueue<String> stdoutLines;
    private final ObjectMapper mapper;
    private final PiRpcEventParser parser;
    private final ConcurrentMap<String, CompletableFuture<PiRpcResponse>> pending = new ConcurrentHashMap<>();
    private final BlockingQueue<PiRpcEvent> events = new java.util.concurrent.LinkedBlockingQueue<>();
    private final AtomicBoolean closed = new AtomicBoolean();
    private final Thread pump;
    private volatile String terminalError;
    private volatile boolean stdoutClosed;

    public PiRpcClient(Writer stdin, BlockingQueue<String> stdoutLines, ObjectMapper mapper) {
        this.stdin = stdin;
        this.stdoutLines = stdoutLines;
        this.mapper = mapper;
        this.parser = new PiRpcEventParser(mapper);
        this.pump = new Thread(this::pump, "airp-pi-rpc");
        this.pump.setDaemon(true);
    }

    public void start() {
        pump.start();
    }

    public CompletableFuture<PiRpcResponse> send(PiRpcRequest request) {
        CompletableFuture<PiRpcResponse> future = new CompletableFuture<>();
        pending.put(request.id(), future);
        try {
            writeLine(request.toJsonLine(mapper));
        } catch (IOException ex) {
            pending.remove(request.id());
            future.completeExceptionally(new PiRpcException("写入 pi stdin 失败", ex));
        }
        return future;
    }

    public void trySend(PiRpcRequest request) {
        try {
            writeLine(request.toJsonLine(mapper));
        } catch (IOException ex) {
            throw new PiRpcException("写入 pi stdin 失败", ex);
        }
    }

    public PiRpcResponse await(CompletableFuture<PiRpcResponse> future,
                               Duration timeout,
                               Consumer<PiRpcEvent> onEvent) {
        long deadline = System.nanoTime() + timeout.toNanos();
        while (true) {
            if (future.isDone()) {
                try {
                    return future.join();
                } catch (java.util.concurrent.CompletionException ex) {
                    Throwable cause = ex.getCause() == null ? ex : ex.getCause();
                    if (cause instanceof PiRpcException rpc) {
                        throw rpc;
                    }
                    throw new PiRpcException(cause.getMessage(), cause);
                }
            }
            if (terminalError != null) {
                throw new PiRpcException(terminalError);
            }
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0) {
                throw new PiRpcException("等待 RPC 响应超时");
            }
            PiRpcEvent event = pollEvent(Duration.ofNanos(Math.min(remaining, Duration.ofMillis(100).toNanos())));
            if (onEvent != null) {
                onEvent.accept(event);
            }
        }
    }

    public PiRpcEvent pollEvent(Duration wait) {
        try {
            return events.poll(Math.max(1, wait.toMillis()), TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new PiRpcException("读取 RPC 事件被中断", ex);
        }
    }

    public boolean stdoutClosed() {
        return stdoutClosed;
    }

    public String terminalError() {
        return terminalError;
    }

    private void pump() {
        while (!closed.get()) {
            String line;
            try {
                line = stdoutLines.poll(200, TimeUnit.MILLISECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                break;
            }
            if (line == null) {
                continue;
            }
            if (EOF.equals(line)) {
                stdoutClosed = true;
                if (terminalError == null) {
                    terminalError = "stdout 已关闭";
                }
                failPending(terminalError);
                break;
            }
            if (line.startsWith("\u0000__AIRP_STDOUT_ERROR__")) {
                terminalError = line.substring("\u0000__AIRP_STDOUT_ERROR__".length());
                events.offer(PiRpcEvent.invalid(terminalError));
                failPending(terminalError);
                continue;
            }
            switch (parser.parseLine(line)) {
                case PiRpcEventParser.ParseResult.Empty ignored -> {
                }
                case PiRpcEventParser.ParseResult.Invalid invalid -> {
                    terminalError = "RPC 消息格式错误: " + invalid.reason();
                    events.offer(PiRpcEvent.invalid(terminalError));
                    failPending(terminalError);
                }
                case PiRpcEventParser.ParseResult.RpcResponse response -> {
                    PiRpcResponse body = response.response();
                    if (body.id() == null) {
                        if (!body.success()) {
                            terminalError = body.error() == null ? "pi 返回了没有请求 ID 的错误响应" : body.error();
                            failPending(terminalError);
                        }
                    } else {
                        CompletableFuture<PiRpcResponse> future = pending.remove(body.id());
                        if (future != null) {
                            future.complete(body);
                        }
                    }
                }
                case PiRpcEventParser.ParseResult.RpcEvent event -> events.offer(event.event());
            }
        }
    }

    private void failPending(String message) {
        PiRpcException exception = new PiRpcException(message);
        pending.forEach((id, future) -> future.completeExceptionally(exception));
        pending.clear();
    }

    private synchronized void writeLine(String json) throws IOException {
        if (closed.get()) {
            throw new IOException("stdin 已关闭");
        }
        stdin.write(json);
        stdin.write('\n');
        stdin.flush();
    }

    @Override
    public void close() {
        if (!closed.compareAndSet(false, true)) {
            return;
        }
        pump.interrupt();
        failPending("RPC 客户端已关闭");
        try {
            stdin.close();
        } catch (IOException ignored) {
            // 进程退出时关闭 stdin 失败不影响结果收敛。
        }
    }
}
