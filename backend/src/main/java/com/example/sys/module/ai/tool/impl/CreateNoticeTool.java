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
 * 新建公告（写操作）。需要 demo:notice:add 权限，且不自动执行——必须经前端人工确认后由
 * /ai/chat/confirm 触发。安全取向：AI 新建的公告<b>一律为草稿(status=0)</b>，发布须人工另行操作，
 * 杜绝「AI 直接对外发布」。这是「新增业务模块后如何让 AI 按权限写入其数据」的示例写工具。
 */
@Component
@RequiredArgsConstructor
public class CreateNoticeTool implements AiTool {

    private final DemoNoticeService noticeService;

    @Override
    public String name() {
        return "notice_create";
    }

    @Override
    public String module() {
        return "notice";
    }

    @Override
    public String description() {
        return "新建一条公告（保存为草稿，不自动发布）。这是写操作，执行前需要用户确认。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .string("title", "标题，必填，1-100 个字符")
                .string("content", "正文内容，可选")
                .integer("type", "类型，可选：1通知 2公告；不填默认 1", List.of(1, 2))
                .required("title")
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:notice:add";
    }

    @Override
    public boolean write() {
        return true;
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        String title = ToolArgs.str(args, "title");
        if (StrUtil.isBlank(title)) {
            throw BizException.raw("缺少有效的 title 参数");
        }
        title = title.trim();
        if (title.length() > 100) {
            throw BizException.raw("标题长度不能超过 100 个字符");
        }

        DemoNotice notice = new DemoNotice();
        notice.setTitle(title);
        notice.setContent(StrUtil.nullToEmpty(ToolArgs.str(args, "content")).trim());
        notice.setType(parseType(args.get("type")));
        notice.setStatus(0); // 关键：AI 新建的公告一律为草稿，发布须人工操作
        noticeService.save(notice);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", notice.getId());
        result.put("title", notice.getTitle());
        result.put("status", DemoNoticeService.statusLabel(notice.getStatus()));
        result.put("message", "公告已创建为草稿，如需发布请到「公告管理」页操作");
        return result;
    }

    private Integer parseType(Object v) {
        if (v == null) {
            return 1;
        }
        int t;
        if (v instanceof Number n) {
            t = n.intValue();
        } else {
            try {
                t = Integer.parseInt(v.toString().trim());
            } catch (NumberFormatException e) {
                return 1;
            }
        }
        return t == 2 ? 2 : 1;
    }
}
