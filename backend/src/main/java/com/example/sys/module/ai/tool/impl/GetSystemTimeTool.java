package com.example.sys.module.ai.tool.impl;

import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/** 获取服务器当前时间。无需权限。 */
@Component
public class GetSystemTimeTool implements AiTool {

    @Override
    public String name() {
        return "get_system_time";
    }

    @Override
    public String module() {
        return "system";
    }

    @Override
    public String description() {
        return "获取服务器当前日期与时间。当用户询问现在几点、今天日期时使用。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create().build();
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        LocalDateTime now = LocalDateTime.now();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("datetime", now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        result.put("zone", ZoneId.systemDefault().getId());
        result.put("weekday", now.getDayOfWeek().toString());
        return result;
    }
}
