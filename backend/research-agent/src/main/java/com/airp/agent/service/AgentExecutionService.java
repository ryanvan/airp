package com.airp.agent.service;

import com.airp.model.enums.ExecutionStatus;
import com.airp.runtime.executor.AgentExecutionResult;
import com.airp.runtime.executor.PiAgentExecutor;
import com.airp.runtime.workspace.ReadOnlyWorkspacePreparer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;

/**
 * 先做只读快照，再调用 Runtime。原始项目目录不会作为 pi 的工作目录。
 */
@Service
public class AgentExecutionService {

    private static final Logger log = LoggerFactory.getLogger(AgentExecutionService.class);
    private static final String READ_ONLY_RULE = "只允许阅读和分析，不允许修改、删除或创建任何文件。";

    private final PiAgentExecutor executor;
    private final ReadOnlyWorkspacePreparer preparer;
    private final WorkspaceLocation workspaceLocation;

    public AgentExecutionService(PiAgentExecutor executor,
                                 ReadOnlyWorkspacePreparer preparer,
                                 WorkspaceLocation workspaceLocation) {
        this.executor = executor;
        this.preparer = preparer;
        this.workspaceLocation = workspaceLocation;
    }

    public AgentExecutionResult execute(AgentRunCommand command) {
        String prompt = command.systemPrompt() == null || command.systemPrompt().isBlank()
                ? READ_ONLY_RULE
                : command.systemPrompt().strip() + "\n" + READ_ONLY_RULE;
        AgentRunCommand secured = new AgentRunCommand(
                command.executionId(),
                command.taskId(),
                command.question(),
                prompt,
                command.provider(),
                command.model(),
                command.projectPath(),
                command.timeout(),
                command.cancellation(),
                command.environment()
        );
        Path snapshot = null;
        LocalDateTime startedAt = LocalDateTime.now();
        long startedMillis = System.currentTimeMillis();
        try {
            snapshot = preparer.prepare(secured.projectPath(), workspaceLocation.tempRoot());
            return executor.execute(secured.toContext(snapshot));
        } catch (IOException ex) {
            return new AgentExecutionResult(
                    secured.executionId(),
                    secured.taskId(),
                    ExecutionStatus.FAILED,
                    null,
                    "创建只读工作区失败: " + ex.getMessage(),
                    startedAt,
                    LocalDateTime.now(),
                    Math.max(0, System.currentTimeMillis() - startedMillis),
                    null,
                    null,
                    null
            );
        } finally {
            if (snapshot != null) {
                try {
                    preparer.deleteWorkspace(snapshot, workspaceLocation.tempRoot());
                } catch (IOException ex) {
                    log.warn("清理临时工作区失败。taskId={} cause={}", secured.taskId(), ex.toString());
                }
            }
        }
    }
}
