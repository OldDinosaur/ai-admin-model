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
 * 创建一个新用户（仅基本信息，<b>不分配任何角色</b>）。写操作：不自动执行，必须经前端人工确认后由
 * /ai/chat/confirm 触发。安全取向：AI 不得为新账号分配角色，杜绝“建号顺手提权”，角色一律由管理员在
 * 「用户管理」页人工分配。用户名唯一性、默认密码、BCrypt、默认状态等复用 {@link SysUserService#create}。
 */
@Component
@RequiredArgsConstructor
public class CreateUserTool implements AiTool {

    private final SysUserService userService;

    @Override
    public String name() {
        return "create_user";
    }

    @Override
    public String module() {
        return "user";
    }

    @Override
    public String description() {
        return "创建一个新用户（仅基本信息，不分配任何角色；角色需管理员在「用户管理」页另行分配）。"
                + "这是敏感写操作，执行前需要用户确认。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .string("username", "登录账号，必填，2-50 个字符，建议字母/数字/下划线")
                .string("nickname", "昵称，可选；不填则默认与登录账号相同")
                .string("password", "初始密码，可选；不填则默认为 123456")
                .string("email", "邮箱，可选")
                .string("phone", "手机号，可选")
                .integer("gender", "性别，可选：0未知 1男 2女；不填默认 0", List.of(0, 1, 2))
                .string("remark", "备注，可选")
                .required("username")
                .build();
    }

    @Override
    public String requiredPermission() {
        return "system:user:add";
    }

    @Override
    public boolean write() {
        return true;
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        String username = ToolArgs.str(args, "username");
        if (StrUtil.isBlank(username)) {
            throw BizException.raw("缺少有效的 username 参数");
        }
        username = username.trim();
        if (username.length() < 2 || username.length() > 50) {
            throw BizException.raw("用户名长度需为 2-50 个字符");
        }

        SysUser user = new SysUser();
        user.setUsername(username);
        String nickname = ToolArgs.str(args, "nickname");
        user.setNickname(StrUtil.isBlank(nickname) ? username : nickname.trim());
        user.setEmail(StrUtil.nullToEmpty(ToolArgs.str(args, "email")).trim());
        user.setPhone(StrUtil.nullToEmpty(ToolArgs.str(args, "phone")).trim());
        user.setRemark(StrUtil.nullToEmpty(ToolArgs.str(args, "remark")).trim());
        user.setGender(parseGender(args.get("gender")));
        user.setStatus(1);
        // 关键：不设置 roleIds —— 新用户零角色，AI 不得分配角色

        String password = ToolArgs.str(args, "password");
        // 复用既有创建逻辑：用户名唯一校验、空密码默认 123456、BCrypt、无角色时跳过 saveUserRoles
        userService.create(user, StrUtil.isBlank(password) ? null : password);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("username", user.getUsername());
        result.put("nickname", user.getNickname());
        result.put("message", "用户已创建，未分配任何角色，请到「用户管理」为其分配角色");
        return result;
    }

    private Integer parseGender(Object v) {
        if (v == null) {
            return 0;
        }
        int g;
        if (v instanceof Number n) {
            g = n.intValue();
        } else {
            try {
                g = Integer.parseInt(v.toString().trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return (g == 1 || g == 2) ? g : 0;
    }
}
