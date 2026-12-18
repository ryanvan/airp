package com.airp.web.dto;

import com.airp.model.enums.AgentType;
import com.airp.model.enums.ResearchWorkflow;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TaskSubmitRequest(
        @Schema(description = "已登记的项目 ID", example = "1")
        @NotNull(message = "不能为空") Long projectId,
        @Schema(description = "任务名称", example = "阅读入口")
        @NotBlank(message = "不能为空") @Size(max = 128, message = "不能超过 128 个字符") String taskName,
        @Schema(description = "交给代理的问题", example = "这个仓库的入口在哪里")
        @NotBlank(message = "不能为空") @Size(max = 8000, message = "不能超过 8000 个字符") String question,
        @Schema(description = "代理类型。workflow 为 ARCHITECTURE 时可以不填", example = "PROJECT_ANALYST")
        AgentType agentType,
        @Schema(description = "工作流。缺省 SINGLE；ARCHITECTURE 按五个角色执行", example = "SINGLE")
        ResearchWorkflow workflow,
        @Schema(description = "超时秒数，可空；为空时使用默认超时", example = "300")
        @Min(value = 1, message = "不能小于 1") @Max(value = 3600, message = "不能大于 3600") Integer timeoutSeconds
) {
}
