package com.airp.task.exec;

import com.airp.agent.service.AgentExecutionService;
import com.airp.agent.service.AgentRunCommand;
import com.airp.model.enums.ExecutionStatus;
import com.airp.model.repo.TaskLock;
import com.airp.runtime.executor.AgentExecutionResult;
import com.airp.task.service.TaskCancellationRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 线程池里的执行入口。HTTP 线程只负责把任务放进队列。
 * @author ryanvan
 */
@Service
public class ResearchTaskRunner {

    private static final Logger log = LoggerFactory.getLogger(ResearchTaskRunner.class);

    private final TaskLock taskLock;
    private final TaskCancellationRegistry cancellationRegistry;
    private final TaskExecutionStore store;
    private final AgentExecutionService agentExecutionService;
    private final com.airp.model.repo.ArchitectureRunRepository architectureRuns;
    private final ArchitectureOrchestrator architectureOrchestrator;

    public ResearchTaskRunner(TaskLock taskLock,
                              TaskCancellationRegistry cancellationRegistry,
                              TaskExecutionStore store,
                              AgentExecutionService agentExecutionService,
                              com.airp.model.repo.ArchitectureRunRepository architectureRuns,
                              ArchitectureOrchestrator architectureOrchestrator) {
        this.taskLock = taskLock;
        this.cancellationRegistry = cancellationRegistry;
        this.store = store;
        this.agentExecutionService = agentExecutionService;
        this.architectureRuns = architectureRuns;
        this.architectureOrchestrator = architectureOrchestrator;
    }

    public void run(long taskId) {
        if (!taskLock.tryLock(taskId)) {
            log.info("任务 {} 未获得执行锁，跳过重复执行", taskId);
            return;
        }
        cancellationRegistry.register(taskId);
        try {
            if (architectureRuns.isArchitecture(taskId)) {
                architectureOrchestrator.run(taskId);
                return;
            }
            StartedTask started = store.begin(taskId).orElse(null);
            if (started == null) {
                return;
            }
            AgentExecutionResult result;
            try {
                result = agentExecutionService.execute(toCommand(started));
            } catch (RuntimeException ex) {
                log.error("Agent 执行失败。taskId={}", taskId, ex);
                result = failure(started, ex.getMessage());
            }
            save(started, result);
        } finally {
            cancellationRegistry.clear(taskId);
            taskLock.unlock(taskId);
        }
    }

    private void save(StartedTask started, AgentExecutionResult result) {
        try {
            store.finish(started, result);
        } catch (RuntimeException first) {
            log.error("保存 Agent 结果失败，开始补偿。taskId={}", started.task().id(), first);
            try {
                store.finish(started, failure(started, "结果持久化失败: " + first.getMessage()));
            } catch (RuntimeException second) {
                log.error("补偿保存仍然失败。taskId={}", started.task().id(), second);
            }
        }
    }

    private AgentRunCommand toCommand(StartedTask started) {
        return new AgentRunCommand(
                started.executionId(),
                started.task().id(),
                started.task().taskQuestion(),
                started.agent().systemPrompt(),
                started.agent().modelProvider(),
                started.agent().modelName(),
                Path.of(started.project().projectPath()),
                Duration.ofSeconds(started.agent().timeoutSeconds() != null
                        ? started.agent().timeoutSeconds()
                        : started.task().timeoutSeconds()),
                () -> cancellationRegistry.requested(started.task().id()),
                Map.of(),
                null,
                Map.of()
        );
    }

    private static AgentExecutionResult failure(StartedTask started, String message) {
        LocalDateTime now = LocalDateTime.now();
        return new AgentExecutionResult(
                started.executionId(),
                started.task().id(),
                ExecutionStatus.FAILED,
                null,
                message,
                started.startedAt(),
                now,
                0,
                null,
                null,
                null
        );
    }
}
