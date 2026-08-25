package com.example.sys.module.ai.tool.impl;

import cn.hutool.core.util.StrUtil;
import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolArgs;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import com.example.sys.module.demo.notice.entity.DemoNotice;
import com.example.sys.module.demo.notice.service.DemoNoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 按条件搜索公告（只读）。需要 demo:notice:list 权限——与「公告管理」列表页同权限点，
 * 由 ToolExecutor 按当前登录用户重鉴权：无该权限的用户提问也拿不到数据。
 * <p>这是「新增业务模块后如何让 AI 按权限读取其数据」的示例读工具。
 */
@Component
@RequiredArgsConstructor
public class SearchNoticesTool implements AiTool {

    private static final int LIMIT = 20;
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DemoNoticeService noticeService;

    @Override
    public String name() {
        return "notice_search";
    }

    @Override
    public String module() {
        return "notice";
    }

    @Override
    public String description() {
        return "按关键字/类型/状态搜索公告，返回列表（最多 20 条，含标题与内容），用于分析或后续操作前的查证。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .string("keyword", "搜索关键字，匹配标题或内容；可选")
                .integer("type", "类型筛选，可选：1通知 2公告", List.of(1, 2))
                .integer("status", "状态筛选，可选：0草稿 1已发布", List.of(0, 1))
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:notice:list";
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        String keyword = ToolArgs.str(args, "keyword");
        Integer type = ToolArgs.intOrNull(args, "type");
        Integer status = ToolArgs.intOrNull(args, "status");

        List<DemoNotice> rows = noticeService.list(keyword, status, type, LIMIT);
        List<Map<String, Object>> list = new ArrayList<>();
        for (DemoNotice n : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", n.getId());
            item.put("title", n.getTitle());
            item.put("content", n.getContent());
            item.put("type", DemoNoticeService.typeLabel(n.getType()));
            item.put("status", DemoNoticeService.statusLabel(n.getStatus()));
            item.put("createTime", n.getCreateTime() == null ? "" : n.getCreateTime().format(DTF));
            list.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", list.size());
        result.put("notices", list);
        return result;
    }
}
