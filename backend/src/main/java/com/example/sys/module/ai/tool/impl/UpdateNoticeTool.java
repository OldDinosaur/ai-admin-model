package com.example.sys.module.ai.tool.impl;

import cn.hutool.core.util.StrUtil;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolArgs;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import com.example.sys.module.demo.notice.entity.DemoNotice;
import com.example.sys.module.demo.notice.service.DemoNoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 修改公告（写操作）。需要 demo:notice:edit 权限，不自动执行，须经人工确认后触发。
 * 仅更新传入的字段（局部更新）；可通过传 status=1 发布草稿——但仍是人在回路的一次确认写入。
 */
@Component
@RequiredArgsConstructor
public class UpdateNoticeTool implements AiTool {

    private final DemoNoticeService noticeService;

    @Override
    public String name() {
        return "notice_update";
    }

    @Override
    public String module() {
        return "notice";
    }

    @Override
    public String description() {
        return "修改指定 id 的公告（可改标题/内容/类型/状态，仅更新传入字段；status=1 表示发布）。"
                + "这是写操作，执行前需要用户确认。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .integer("id", "要修改的公告 id，必填")
                .string("title", "新标题，可选，1-100 个字符")
                .string("content", "新正文内容，可选")
                .integer("type", "类型，可选：1通知 2公告", List.of(1, 2))
                .integer("status", "状态，可选：0草稿 1已发布", List.of(0, 1))
                .required("id")
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:notice:edit";
    }

    @Override
    public boolean write() {
        return true;
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        Long id = ToolArgs.longOrNull(args, "id");
        if (id == null) {
            throw BizException.raw("缺少有效的 id 参数");
        }
        DemoNotice notice = noticeService.getById(id);
        if (notice == null) {
            throw BizException.raw("公告不存在：id=" + id);
        }

        String title = ToolArgs.str(args, "title");
        if (StrUtil.isNotBlank(title)) {
            title = title.trim();
            if (title.length() > 100) {
                throw BizException.raw("标题长度不能超过 100 个字符");
            }
            notice.setTitle(title);
        }
        if (args != null && args.containsKey("content") && args.get("content") != null) {
            notice.setContent(args.get("content").toString());
        }
        Integer type = ToolArgs.intOrNull(args, "type");
        if (type != null) {
            notice.setType(type == 2 ? 2 : 1);
        }
        Integer status = ToolArgs.intOrNull(args, "status");
        if (status != null) {
            notice.setStatus(status == 1 ? 1 : 0);
        }
        noticeService.save(notice);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", notice.getId());
        result.put("title", notice.getTitle());
        result.put("status", DemoNoticeService.statusLabel(notice.getStatus()));
        result.put("message", "公告已更新");
        return result;
    }
}
