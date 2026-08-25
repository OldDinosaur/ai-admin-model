package com.example.sys.module.ai.tool.impl;

import cn.hutool.core.util.DesensitizedUtil;
import cn.hutool.core.util.StrUtil;
import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import com.example.sys.module.system.user.entity.SysUser;
import com.example.sys.module.system.user.service.SysUserService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 按关键字搜索用户（脱敏返回）。需要 system:user:list 权限。 */
@Component
@RequiredArgsConstructor
public class SearchUsersTool implements AiTool {

    private static final int LIMIT = 20;

    private final SysUserService userService;

    @Override
    public String name() {
        return "search_users";
    }

    @Override
    public String module() {
        return "user";
    }

    @Override
    public String description() {
        return "按关键字（用户名或昵称）搜索系统用户，返回脱敏后的用户列表（最多 20 条）。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .string("keyword", "搜索关键字，匹配用户名或昵称")
                .required("keyword")
                .build();
    }

    @Override
    public String requiredPermission() {
        return "system:user:list";
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        String keyword = args == null ? null : StrUtil.toStringOrNull(args.get("keyword"));
        List<SysUser> users = userService.page(1, LIMIT, keyword, null).getRecords();
        List<Map<String, Object>> list = new ArrayList<>();
        for (SysUser u : users) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", u.getId());
            item.put("username", u.getUsername());
            item.put("nickname", u.getNickname());
            item.put("email", StrUtil.isBlank(u.getEmail()) ? "" : DesensitizedUtil.email(u.getEmail()));
            item.put("phone", StrUtil.isBlank(u.getPhone()) ? "" : DesensitizedUtil.mobilePhone(u.getPhone()));
            item.put("status", u.getStatus());
            list.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", list.size());
        result.put("users", list);
        return result;
    }
}
