package com.example.sys.module.ai.tool.impl;

import cn.hutool.core.util.StrUtil;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolArgs;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import com.example.sys.module.system.user.entity.SysUser;
import com.example.sys.module.system.user.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 重置指定用户的登录密码。写操作：不自动执行，必须经前端人工确认后由 /ai/chat/confirm 触发。
 * 额外护栏：拒绝通过 AI 重置内置超级管理员（id=1）。
 */
@Component
@RequiredArgsConstructor
public class ResetUserPasswordTool implements AiTool {

    private static final long BUILTIN_ADMIN_ID = 1L;
    private static final String DEFAULT_PWD = "123456";

    private final SysUserService userService;

    @Override
    public String name() {
        return "reset_user_password";
    }

    @Override
    public String module() {
        return "user";
    }

    @Override
    public String description() {
        return "重置指定用户的登录密码为一个新密码（不提供时默认为 123456）。这是敏感写操作，执行前需要用户确认。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .integer("userId", "要重置密码的用户ID")
                .string("newPassword", "新密码，可选；不填则重置为 123456")
                .required("userId")
                .build();
    }

    @Override
    public String requiredPermission() {
        return "system:user:resetPwd";
    }

    @Override
    public boolean write() {
        return true;
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        Long userId = ToolArgs.longOrNull(args, "userId");
        if (userId == null) {
            throw BizException.raw("缺少有效的 userId 参数");
        }
        if (userId == BUILTIN_ADMIN_ID) {
            throw BizException.raw("出于安全考虑，禁止通过 AI 重置内置超级管理员密码");
        }
        SysUser user = userService.getById(userId);
        if (user == null) {
            throw BizException.of("user.notExist");
        }
        String newPwd = args.get("newPassword") == null ? DEFAULT_PWD
                : StrUtil.blankToDefault(StrUtil.toStringOrNull(args.get("newPassword")), DEFAULT_PWD);
        userService.resetPassword(userId, newPwd);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("userId", userId);
        result.put("username", user.getUsername());
        result.put("message", "密码已重置");
        return result;
    }
}
