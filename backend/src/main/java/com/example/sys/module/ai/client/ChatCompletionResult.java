package com.example.sys.module.ai.client;

import java.util.List;

/**
 * 一次（流式）对话补全的结果聚合。
 * content 为增量拼接后的完整文本；reasoning 为思考过程（kimi-k3/k2.6 等模型返回）；
 * toolCalls 非空表示模型请求调用工具；
 * finishReason 常见值：stop / tool_calls / length。
 * promptTokens/completionTokens/totalTokens 为 API 返回的真实用量（0 表示未获取到）。
 */
public record ChatCompletionResult(String content, String reasoning, List<ToolCall> toolCalls, String finishReason,
                                    int promptTokens, int completionTokens, int totalTokens) {

    /** 向后兼容：无 reasoning 和 token 信息时默认为空/0。 */
    public ChatCompletionResult(String content, List<ToolCall> toolCalls, String finishReason) {
        this(content, "", toolCalls, finishReason, 0, 0, 0);
    }

    /** 向后兼容：无 token 信息时默认为 0。 */
    public ChatCompletionResult(String content, String reasoning, List<ToolCall> toolCalls, String finishReason) {
        this(content, reasoning, toolCalls, finishReason, 0, 0, 0);
    }

    public boolean wantsTools() {
        return toolCalls != null && !toolCalls.isEmpty();
    }

    public boolean hasUsage() {
        return totalTokens > 0;
    }

    /**
     * 非流式测试调用的结果，含真实 token 用量。
     * contextWindow 为模型最大上下文窗口（输入+输出），基于模型名匹配内置表，0 表示未知。
     * reasoning 为思考过程内容（如有），用于前端展示模型思考能力。
     */
    public record TestResult(String content, String reasoning, int promptTokens, int completionTokens, int totalTokens, int contextWindow) {
        /** 向后兼容：无 reasoning 和 contextWindow 时默认为空/0。 */
        public TestResult(String content, int promptTokens, int completionTokens, int totalTokens) {
            this(content, "", promptTokens, completionTokens, totalTokens, 0);
        }

        /** 向后兼容：无 contextWindow 时默认为 0。 */
        public TestResult(String content, String reasoning, int promptTokens, int completionTokens, int totalTokens) {
            this(content, reasoning, promptTokens, completionTokens, totalTokens, 0);
        }
    }
}
