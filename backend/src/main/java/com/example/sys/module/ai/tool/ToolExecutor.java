package com.example.sys.module.ai.tool;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.example.sys.module.ai.service.AiAuditService;
import com.example.sys.module.ai.service.SysAiToolService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import lombok.extern.slf4j.Slf4j;

/**
 * 工具执行器：所有工具调用的唯一安全闸门。
 * <p>无论调用来自自动只读回合还是人工确认的写操作，都在此：
 * <ol>
 *   <li>校验工具是否被管理员禁用（模型/前端不可绕过）；</li>
 *   <li>以【当前登录用户】重新鉴权（模型不可信）；</li>
 *   <li>执行工具（带超时保护，默认 30 秒）；</li>
 *   <li>写入审计（成功或失败/拒绝都记录）。</li>
 * </ol>
 * 本方法不抛异常，统一返回 {@link ToolResult}，便于把错误作为数据回传模型。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ToolExecutor {

    private static final int TOOL_TIMEOUT_SECONDS = 30;

    private final ToolRegistry registry;
    private final AiAuditService auditService;
    private final SysAiToolService aiToolService;

    public ToolResult execute(String name, Map<String, Object> args, ToolContext ctx) {
        String argJson = args == null ? "{}" : JSONUtil.toJsonStr(args);
        AiTool tool = registry.get(name);

        // 未知工具
        if (tool == null) {
            safeRecord(ctx.user().getUserId(), ctx.conversationId(), name,
                    argJson, "未知工具", 0, ctx.ip(), ctx.model());
            return ToolResult.error("unknown_tool: 未注册的工具 " + name);
        }

        // 工具级开关：被管理员禁用的工具，即便模型/前端硬调也拒绝并审计
        if (!aiToolService.isEnabled(name)) {
            safeRecord(ctx.user().getUserId(), ctx.conversationId(), name,
                    argJson, "工具已禁用", 0, ctx.ip(), ctx.model());
            return ToolResult.error("tool_disabled: 该工具已被管理员禁用");
        }

        // 服务端重新鉴权
        String perm = tool.requiredPermission();
        if (StrUtil.isNotBlank(perm) && !ctx.user().hasPermission(perm)) {
            safeRecord(ctx.user().getUserId(), ctx.conversationId(), name,
                    argJson, "权限不足，需要 " + perm, 0, ctx.ip(), ctx.model());
            return ToolResult.error("permission_denied: 当前用户无权执行该操作（需要权限 " + perm + "）");
        }

        // 执行 + 审计（带超时保护，防止恶意/异常工具长时间阻塞）
        try {
            Object data = CompletableFuture.supplyAsync(() -> tool.execute(args, ctx))
                    .get(TOOL_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            String summary = JSONUtil.toJsonStr(data);
            safeRecord(ctx.user().getUserId(), ctx.conversationId(), name,
                    argJson, summary, 1, ctx.ip(), ctx.model());
            return ToolResult.ok(data);
        } catch (TimeoutException e) {
            log.warn("工具[{}]执行超时({}s)", name, TOOL_TIMEOUT_SECONDS);
            safeRecord(ctx.user().getUserId(), ctx.conversationId(), name,
                    argJson, "执行超时", 0, ctx.ip(), ctx.model());
            return ToolResult.error("execution_timeout: 工具执行超时");
        } catch (Exception e) {
            Throwable cause = e.getCause() != null ? e.getCause() : e;
            String msg = cause.getMessage() == null ? cause.getClass().getSimpleName() : cause.getMessage();
            log.warn("工具[{}]执行失败: {}", name, msg);
            safeRecord(ctx.user().getUserId(), ctx.conversationId(), name,
                    argJson, "执行失败: " + msg, 0, ctx.ip(), ctx.model());
            return ToolResult.error("execution_error: " + msg);
        }
    }

    /** 审计记录安全包装：审计失败绝不影响主流程。 */
    private void safeRecord(Long userId, Long conversationId, String toolName,
                            String argJson, String resultSummary, int status, String ip, String model) {
        try {
            auditService.record(userId, conversationId, toolName, argJson, resultSummary, status, ip, model);
        } catch (Exception e) {
            log.warn("提交审计记录失败（不影响主流程）: {}", e.getMessage());
    }
}

}
