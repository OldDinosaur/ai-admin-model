package com.example.sys.module.ai.tool;

/** 工具执行结果。ok=false 时 error 为原因（会作为数据回传模型或提示前端）。 */
public record ToolResult(boolean ok, Object data, String error) {

    public static ToolResult ok(Object data) {
        return new ToolResult(true, data, null);
    }

    public static ToolResult error(String error) {
        return new ToolResult(false, null, error);
    }
}
