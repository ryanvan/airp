package com.airp.model.domain;

/**
 * 任务详情里给调用方看的最终结果摘要。中间流式输出不进入这里。
 */
public record TaskResultView(
        Long taskId,
        String finalOutput,
        String errorMessage,
        String executionId
) {
}
