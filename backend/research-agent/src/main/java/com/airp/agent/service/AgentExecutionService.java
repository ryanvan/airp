package com.airp.agent.service;

import com.airp.model.enums.ExecutionStatus;
import com.airp.runtime.executor.AgentExecutionResult;
import com.airp.runtime.executor.PiAgentExecutor;
import com.airp.runtime.process.PiRuntimeSettings;
import com.airp.runtime.workspace.ReadOnlyWorkspacePreparer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 先做只读快照，再调用 Runtime。原始项目目录不会作为 pi 的工作目录。
 * @author ryanvan
 */
@Service
public class AgentExecutionService {

    private static final Logger log = LoggerFactory.getLogger(AgentExecutionService.class);
    private static final String READ_ONLY_RULE = "只允许阅读和分析，不允许修改、删除或创建任何文件。";
    private static final String READ_TOOLS_RULE = """
            当前工作目录是已登记项目的只读副本。回答前必须用 read、grep、find、ls 查看其中的文件，再根据文件内容作答。
            不要修改、删除或创建任何文件，也不要执行会改写项目的命令。
            """;

    private final PiAgentExecutor executor;
    private final ReadOnlyWorkspacePreparer preparer;
    private final WorkspaceLocation workspaceLocation;
    private final PiRuntimeSettings runtimeSettings;

    public AgentExecutionService(PiAgentExecutor executor,
                                 ReadOnlyWorkspacePreparer preparer,
                                 WorkspaceLocation workspaceLocation,
                                 PiRuntimeSettings runtimeSettings) {
        this.executor = executor;
        this.preparer = preparer;
        this.workspaceLocation = workspaceLocation;
        this.runtimeSettings = runtimeSettings;
    }

    public AgentExecutionResult execute(AgentRunCommand command) {
        String rule = runtimeSettings.noTools() ? READ_ONLY_RULE : READ_TOOLS_RULE.strip();
        if (command.tools() != null && command.tools().contains("web_fetch")) {
            rule = rule + "\n你可以使用 web_fetch 打开公开的 HTTP 和 HTTPS 页面。不要访问内网、本机、链路本地地址或云厂商元数据地址。";
        }
        String prompt = command.systemPrompt() == null || command.systemPrompt().isBlank()
                ? rule
                : command.systemPrompt().strip() + "\n" + rule;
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
                command.environment(),
                command.tools(),
                command.priorArtifacts()
        );
        Path snapshot = null;
        LocalDateTime startedAt = LocalDateTime.now();
        long startedMillis = System.currentTimeMillis();
        try {
            Map<String, String> prior = secured.priorArtifacts() == null ? Map.of() : secured.priorArtifacts();
            snapshot = preparer.prepare(secured.projectPath(), workspaceLocation.tempRoot(), prior);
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
