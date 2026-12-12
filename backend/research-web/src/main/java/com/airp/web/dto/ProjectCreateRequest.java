package com.airp.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProjectCreateRequest(
        @Schema(description = "项目名称", example = "示例仓库")
        @NotBlank(message = "不能为空") @Size(max = 128, message = "不能超过 128 个字符") String projectName,
        @Schema(description = "工作区绝对路径，必须位于允许的根目录下", example = "/Users/Shared/airp-workspaces/demo")
        @NotBlank(message = "不能为空") @Size(max = 1024, message = "不能超过 1024 个字符") String projectPath,
        @Schema(description = "项目说明，可空")
        @Size(max = 2000, message = "不能超过 2000 个字符") String projectDescription
) {
}
