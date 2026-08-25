package com.example.sys.module.ai.client;

/** 模型请求的一次工具调用（流式增量拼装完成后的结果）。 */
public record ToolCall(String id, String name, String arguments) {
}
