package com.airp.task.recovery;

import com.airp.model.repo.AgentExecutionRepository;
import com.airp.model.repo.ArchitectureRunRepository;
import com.airp.model.repo.ResearchTaskRepository;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 进程重启后，内存里的线程池和 pi 子进程都已经不在了。
 * 遗留的 PENDING、QUEUED、RUNNING、CANCEL_REQUESTED 一律记为失败。
 * @author ryanvan
 */
@Component
public class UnfinishedTaskRecovery implements ApplicationListener<ContextRefreshedEvent> {

    private static final Logger log = LoggerFactory.getLogger(UnfinishedTaskRecovery.class);
    private static final String REASON = "服务中断，遗留任务无法恢复";

    private final ResearchTaskRepository tasks;
    private final AgentExecutionRepository executions;
    private final ArchitectureRunRepository architectureRuns;
    private final AtomicBoolean recovered = new AtomicBoolean();

    public UnfinishedTaskRecovery(ResearchTaskRepository tasks,
                                  AgentExecutionRepository executions,
                                  ArchitectureRunRepository architectureRuns) {
        this.tasks = tasks;
        this.executions = executions;
        this.architectureRuns = architectureRuns;
    }

    @Override
    public void onApplicationEvent(@NotNull ContextRefreshedEvent event) {
        if (!recovered.compareAndSet(false, true)) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        int taskCount = tasks.failUnfinished(REASON, now);
        int executionCount = executions.failUnfinished(REASON, now);
        int stepCount = architectureRuns.failUnfinished(REASON, now);
        if (taskCount > 0 || executionCount > 0 || stepCount > 0) {
            log.warn("启动恢复：{} 个任务、{} 条执行记录、{} 个工作流步骤已标记为失败", taskCount, executionCount, stepCount);
        }
    }
}
