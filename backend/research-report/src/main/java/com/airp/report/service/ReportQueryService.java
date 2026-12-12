package com.airp.report.service;

import com.airp.model.domain.AgentExecution;
import com.airp.model.domain.TaskResultView;
import com.airp.model.repo.AgentExecutionRepository;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * 第一阶段不生成报告正文，只从已持久化的执行记录中取出最近一次结果。
 */
@Service
public class ReportQueryService {

    private final AgentExecutionRepository executions;

    public ReportQueryService(AgentExecutionRepository executions) {
        this.executions = executions;
    }

    public Optional<TaskResultView> latest(long taskId) {
        return executions.findByTaskId(taskId).stream()
                .reduce((first, second) -> second)
                .map(this::toView);
    }

    private TaskResultView toView(AgentExecution execution) {
        return new TaskResultView(
                execution.taskId(),
                execution.outputContent(),
                execution.errorMessage(),
                execution.executionId()
        );
    }
}
