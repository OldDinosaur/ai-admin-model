package com.example.sys.module.ai.dto;

import jakarta.validation.constraints.NotBlank;

/** 确认执行写操作工具（人在回路）。A4: 凭服务端暂存的 confirmToken 取回参数，确保所见即所批。 */
public record ConfirmReq(
        @NotBlank(message = "确认令牌不能为空") String confirmToken
) {
}
