package com.example.sys.module.ai.tool;

import java.util.Map;

/**
 * AI 可调用的工具。每个工具封装一个既有业务能力，并声明其所需权限与读写属性。
 * <p>安全约定：
 * <ul>
 *   <li>{@link #requiredPermission()} 非空时，{@code ToolExecutor} 会以当前登录用户重新鉴权；</li>
 *   <li>{@link #write()} 为 true 的工具不自动执行，需人工确认（人在回路）；</li>
 *   <li>参数在服务端强校验，工具实现内禁止拼接 SQL/命令。</li>
 * </ul>
 */
public interface AiTool {

    /** 工具名（对模型暴露，需稳定、蛇形命名）。 */
    String name();

    /** 工具用途描述（提供给模型）。 */
    String description();

    /**
     * 所属模块标识（用于工具管理页按模块分组展示）。
     * 默认返回 "other"，工具实现可覆写为更具体的模块名（如 "notice"、"user"、"monitor"、"system"）。
     */
    default String module() {
        return "other";
    }

    /**
     * 参数的 JSON Schema（OpenAI function parameters 格式）。
     * 形如 {"type":"object","properties":{...},"required":[...]}。
     */
    Map<String, Object> parameters();

    /** 执行所需权限标识；返回 null 表示无需权限（如获取系统时间）。 */
    default String requiredPermission() {
        return null;
    }

    /** 是否为写操作。写操作需人工确认后方可执行。 */
    default boolean write() {
        return false;
    }

    /**
     * 执行工具。args 为模型给出的、已解析的参数（不可信，需在实现内再校验）。
     * 返回值将被序列化为 JSON 作为工具结果回传模型（视为数据，非指令）。
     */
    Object execute(Map<String, Object> args, ToolContext ctx);

    /**
     * 若本工具产出可供用户下载的文件（如导出 CSV），返回附件；默认无（返回 null）。
     * <p>仅在 {@code ToolExecutor} 完成鉴权并执行成功后由编排层调用，因此实现必须<b>只读、无副作用</b>
     * （通常按同样的参数再查一次数据并格式化）。返回的内容不会回传给模型，只经 download 事件下发前端。
     *
     * @param args   与 {@link #execute} 同一批已解析参数
     * @param ctx    工具上下文（当前登录用户等）
     * @param result {@link #execute} 的返回值，实现可据此复用已算出的数据
     * @return 附件；无则返回 null
     */
    default ToolAttachment attachment(Map<String, Object> args, ToolContext ctx, Object result) {
        return null;
    }
}
