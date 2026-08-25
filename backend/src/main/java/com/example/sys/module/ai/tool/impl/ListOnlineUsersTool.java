package com.example.sys.module.ai.tool.impl;

import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import com.example.sys.module.monitor.service.MonitorService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

/** 列出当前在线用户。需要 monitor:online:list 权限。 */
@Component
@RequiredArgsConstructor
public class ListOnlineUsersTool implements AiTool {

    private final MonitorService monitorService;

    @Override
    public String name() {
        return "list_online_users";
    }

    @Override
    public String module() {
        return "monitor";
    }

    @Override
    public String description() {
        return "列出当前在线的用户（用户名、IP、浏览器、登录时间）。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create().build();
    }

    @Override
    public String requiredPermission() {
        return "monitor:online:list";
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        var online = monitorService.onlineUsers(null);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", online.size());
        result.put("users", online);
        return result;
    }
}
