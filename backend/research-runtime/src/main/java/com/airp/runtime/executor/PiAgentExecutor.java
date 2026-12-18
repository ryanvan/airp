package com.airp.runtime.executor;

import com.airp.model.enums.ExecutionStatus;
import com.airp.runtime.process.PiCommandLine;
import com.airp.runtime.process.PiProcessConfig;
import com.airp.runtime.process.PiProcessEnvironment;
import com.airp.runtime.process.PiProcessHandle;
import com.airp.runtime.process.PiProcessManager;
import com.airp.runtime.process.PiRuntimeSettings;
import com.airp.runtime.process.PiVersionProbe;
import com.airp.runtime.rpc.PiRpcClient;
import com.airp.runtime.rpc.PiRpcEvent;
import com.airp.runtime.rpc.PiRpcException;
import com.airp.runtime.rpc.PiRpcRequest;
import com.airp.runtime.rpc.PiRpcResponse;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 单次研究的执行器：启动独立进程、发送 prompt、只把 agent_end 当作最终结果。
 * @author ryanvan
 */
public final class PiAgentExecutor {

    private static final Logger log = LoggerFactory.getLogger(PiAgentExecutor.class);
    private static final int MAX_OUTPUT_CHARS = 1_000_000;
    private static final int MAX_SYSTEM_PROMPT_CHARS = 20_000;

    private final PiProcessManager processManager;
    private final PiRuntimeSettings settings;
    private final ObjectMapper mapper;
    private final String configuredApiKey;

    public PiAgentExecutor(PiProcessManager processManager, PiRuntimeSettings settings, ObjectMapper mapper) {
        this(processManager, settings, mapper, null);
    }

    public PiAgentExecutor(PiProcessManager processManager,
                           PiRuntimeSettings settings,
                           ObjectMapper mapper,
                           String configuredApiKey) {
        this.processManager = processManager;
        this.settings = settings;
        this.mapper = mapper;
        this.configuredApiKey = blank(configuredApiKey) ? null : configuredApiKey;
    }

    public AgentExecutionResult execute(AgentExecutionContext context) {
        LocalDateTime startedAt = LocalDateTime.now();
        long startedMillis = System.currentTimeMillis();
        PiProcessHandle handle = null;
        PiRpcClient client = null;
        try {
            AgentExecutionResult rejected = rejectBeforeStart(context, startedAt, startedMillis);
            if (rejected != null) {
                return rejected;
            }
            Path executable = PiVersionProbe.resolveExecutable(settings.executable());
            if (!Files.isExecutable(executable)) {
                return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED,
                        null, "pi 命令不存在: " + settings.executable(), null, null, null);
            }
            String versionOutput = PiVersionProbe.read(executable);
            if (!PiVersionProbe.matches(versionOutput, settings.version())) {
                return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED,
                        null, "pi 版本与锁定版本不一致，期望 " + settings.version()
                                + "，实际输出: " + abbreviate(versionOutput, 300),
                        null, null, null);
            }
            String apiKey = PiProcessEnvironment.firstPresent(
                    context.environment().get("PI_API_KEY"),
                    configuredApiKey,
                    System.getenv("PI_API_KEY"));
            if (settings.requireApiKey() && blank(apiKey)) {
                return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED,
                        null, "配置错误: API Key 未配置", null, null, null);
            }
            String provider = PiProcessEnvironment.firstPresent(context.provider(), settings.provider());
            String credentialVariable = PiProcessEnvironment.credentialVariable(provider);
            Map<String, String> environment = PiProcessEnvironment.withApiKey(
                    context.environment(),
                    provider,
                    apiKey,
                    credentialVariable == null ? null : System.getenv(credentialVariable));
            List<String> command = PiCommandLine.build(executable, settings, context);
            handle = processManager.start(new PiProcessConfig(
                    command,
                    context.workingDirectory(),
                    environment,
                    context.taskId(),
                    Duration.ofSeconds(2)
            ));
            long pid = handle.pid();
            client = new PiRpcClient(handle.stdinWriter(), handle.stdoutLines(), mapper);
            client.start();
            Instant deadline = Instant.now().plus(context.timeout());
            String sessionId = readSession(client, context, deadline);
            CompletableFuture<PiRpcResponse> promptFuture = client.send(PiRpcRequest.prompt(mapper, context.question()));
            Turn turn = new Turn();
            while (true) {
                if (context.cancellation().getAsBoolean()) {
                    abort(client, handle);
                    return finish(context, startedAt, startedMillis, ExecutionStatus.CANCELLED,
                            turn.text, "用户已取消", handle.awaitExit(Duration.ZERO, false), pid, sessionId);
                }
                if (Instant.now().isAfter(deadline)) {
                    abort(client, handle);
                    return finish(context, startedAt, startedMillis, ExecutionStatus.TIMEOUT,
                            null, "任务执行超时", handle.awaitExit(Duration.ZERO, false), pid, sessionId);
                }
                PiRpcEvent event = client.pollEvent(Duration.ofMillis(150));
                if (event != null) {
                    if (event.textDelta()) {
                        continue;
                    }
                    if (event.agentEnd()) {
                        turn.sawAgentEnd = true;
                        turn.text = abbreviate(event.finalText(), MAX_OUTPUT_CHARS);
                        turn.error = event.fatal() ? event.failureMessage() : null;
                    } else if (event.fatal()) {
                        turn.error = event.failureMessage();
                        break;
                    }
                }
                if (turn.error != null) {
                    break;
                }
                if (turn.sawAgentEnd && promptSettled(promptFuture)) {
                    break;
                }
                if (client.stdoutClosed() && !turn.sawAgentEnd) {
                    turn.error = client.terminalError() == null ? "stdout 提前关闭" : client.terminalError();
                    break;
                }
            }
            PiRpcResponse promptResponse = successfulResponse(promptFuture);
            if (turn.error != null) {
                Integer exit = handle.awaitExit(settings.abortGrace(), true);
                return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED,
                        turn.text, turn.error, exit, pid, sessionId);
            }
            if (promptResponse != null && !promptResponse.success()) {
                Integer exit = handle.awaitExit(settings.abortGrace(), true);
                String message = promptResponse.error() == null ? "prompt 命令返回失败" : promptResponse.error();
                return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED,
                        turn.text, message, exit, pid, sessionId);
            }
            if (!turn.sawAgentEnd) {
                Integer exit = handle.awaitExit(settings.abortGrace(), true);
                String message = exit != null && exit != 0
                        ? "pi 进程异常退出，退出码 " + exit
                        : "进程已结束，但没有收到 agent_end";
                return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED,
                        null, message, exit, pid, sessionId);
            }
            client.close();
            client = null;
            Integer exit = handle.awaitExit(Duration.ofSeconds(5), false);
            boolean forced = false;
            if (exit == null) {
                forced = true;
                exit = handle.awaitExit(settings.abortGrace(), true);
            }
            if (!forced && exit != 0) {
                return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED,
                        turn.text, "进程退出码非零: " + exit, exit, pid, sessionId);
            }
            if (turn.text == null || turn.text.isBlank()) {
                return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED,
                        null, "agent_end 中没有可用的最终文本", exit, pid, sessionId);
            }
            return finish(context, startedAt, startedMillis, ExecutionStatus.SUCCEEDED,
                    turn.text, null, exit, pid, sessionId);
        } catch (PiRpcException ex) {
            ExecutionStatus status = ExecutionStatus.FAILED;
            if ("用户已取消".equals(ex.getMessage()) || context.cancellation().getAsBoolean()) {
                status = ExecutionStatus.CANCELLED;
            } else if ("任务执行超时".equals(ex.getMessage())) {
                status = ExecutionStatus.TIMEOUT;
            }
            Integer exit = handle == null ? null : handle.awaitExit(Duration.ofSeconds(1), true);
            return finish(context, startedAt, startedMillis, status,
                    null, ex.getMessage(), exit, handle == null ? null : handle.pid(), null);
        } catch (RuntimeException ex) {
            log.error("Agent 执行出现未预期异常。taskId={}", context.taskId(), ex);
            return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED,
                    null, ex.getMessage(), null, handle == null ? null : handle.pid(), null);
        } finally {
            if (client != null) {
                client.close();
            }
            processManager.release(handle);
        }
    }

    private String readSession(PiRpcClient client, AgentExecutionContext context, Instant deadline) {
        Duration remaining = Duration.between(Instant.now(), deadline);
        if (remaining.isNegative() || remaining.isZero()) {
            throw new PiRpcException("任务执行超时");
        }
        Duration budget = remaining.compareTo(Duration.ofSeconds(20)) > 0 ? Duration.ofSeconds(20) : remaining;
        PiRpcResponse response;
        try {
            response = client.await(
                    client.send(PiRpcRequest.getState(mapper)),
                    budget,
                    event -> {
                        if (context.cancellation().getAsBoolean()) {
                            throw new PiRpcException("用户已取消");
                        }
                        if (event != null && event.fatal()) {
                            throw new PiRpcException(event.failureMessage());
                        }
                    }
            );
        } catch (PiRpcException ex) {
            if ("等待 RPC 响应超时".equals(ex.getMessage()) && !Instant.now().plusMillis(200).isBefore(deadline)) {
                throw new PiRpcException("任务执行超时");
            }
            throw ex;
        }
        if (!response.success()) {
            throw new PiRpcException(response.error() == null ? "get_state 失败" : response.error());
        }
        JsonNode data = response.data();
        if (data != null && data.hasNonNull("sessionId")) {
            return data.get("sessionId").asText();
        }
        return null;
    }

    private void abort(PiRpcClient client, PiProcessHandle handle) {
        try {
            client.trySend(PiRpcRequest.abort(mapper));
        } catch (RuntimeException ex) {
            log.warn("发送 abort 失败，将强制结束进程。cause={}", ex.toString());
        }
        handle.awaitExit(settings.abortGrace(), true);
    }

    private AgentExecutionResult rejectBeforeStart(AgentExecutionContext context,
                                                   LocalDateTime startedAt,
                                                   long startedMillis) {
        if (context.question() == null || context.question().isBlank()) {
            return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED, null, "研究问题不能为空", null, null, null);
        }
        if (context.systemPrompt() != null && context.systemPrompt().length() > MAX_SYSTEM_PROMPT_CHARS) {
            return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED, null, "系统提示词过长", null, null, null);
        }
        if (context.workingDirectory() == null || !Files.isDirectory(context.workingDirectory())) {
            return finish(context, startedAt, startedMillis, ExecutionStatus.FAILED, null, "Agent 工作目录不存在", null, null, null);
        }
        return null;
    }

    private static boolean promptSettled(CompletableFuture<PiRpcResponse> promptFuture) {
        return promptFuture.isDone();
    }

    private static PiRpcResponse successfulResponse(CompletableFuture<PiRpcResponse> promptFuture) {
        if (!promptFuture.isDone() || promptFuture.isCompletedExceptionally() || promptFuture.isCancelled()) {
            return null;
        }
        return promptFuture.join();
    }

    private static AgentExecutionResult finish(AgentExecutionContext context,
                                               LocalDateTime startedAt,
                                               long startedMillis,
                                               ExecutionStatus status,
                                               String output,
                                               String error,
                                               Integer exitCode,
                                               Long processId,
                                               String sessionId) {
        LocalDateTime completedAt = LocalDateTime.now();
        return new AgentExecutionResult(
                context.executionId(),
                context.taskId(),
                status,
                output,
                abbreviate(error, 4000),
                startedAt,
                completedAt,
                Math.max(0, System.currentTimeMillis() - startedMillis),
                exitCode,
                processId,
                sessionId
        );
    }

    private static boolean blank(String value) {
        return value == null || value.isBlank();
    }

    private static String abbreviate(String value, int max) {
        if (value == null || value.length() <= max) {
            return value;
        }
        return value.substring(0, max);
    }

    private static final class Turn {
        private boolean sawAgentEnd;
        private String text;
        private String error;
    }
}
