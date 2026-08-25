package com.example.sys.module.ai.tool.impl;

import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import com.example.sys.module.monitor.service.MonitorService;
import com.example.sys.module.system.menu.mapper.SysMenuMapper;
import com.example.sys.module.system.role.mapper.SysRoleMapper;
import com.example.sys.module.system.user.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** 系统概览统计（用户/角色/菜单/在线数）。需要 monitor:dashboard 权限。 */
@Component
@RequiredArgsConstructor
public class QuerySystemStatsTool implements AiTool {

    private final SysUserMapper userMapper;
    private final SysRoleMapper roleMapper;
    private final SysMenuMapper menuMapper;
    private final MonitorService monitorService;

    @Override
    public String name() {
        return "query_system_stats";
    }

    @Override
    public String module() {
        return "monitor";
    }

    @Override
    public String description() {
        return "查询系统概览统计数据：用户总数、角色总数、菜单总数、当前在线用户数。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create().build();
    }

    @Override
    public String requiredPermission() {
        return "monitor:dashboard";
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalUsers", userMapper.selectCount(null));
        result.put("totalRoles", roleMapper.selectCount(null));
        result.put("totalMenus", menuMapper.selectCount(null));
        result.put("onlineUsers", monitorService.onlineCount());
        return result;
    }
}
