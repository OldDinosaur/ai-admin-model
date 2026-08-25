package com.example.sys.module.ai.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/** 发起对话请求。conversationId 为空表示新会话；modelId 为空则用默认模型。 */
public record ChatReq(
        Long conversationId,
        Long modelId,
        @NotBlank(message = "消息内容不能为空") String message,
        List<String> fileTokens
) {
}
