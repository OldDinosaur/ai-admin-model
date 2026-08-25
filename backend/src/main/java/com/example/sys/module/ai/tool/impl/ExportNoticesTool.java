package com.example.sys.module.ai.tool.impl;

import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolArgs;
import com.example.sys.module.ai.tool.ToolAttachment;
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
 * 导出公告为 CSV（只读，无需人工确认）。需要 demo:notice:export 权限。
 * <p>导出本身不改数据，故 {@link #write()} 为 false、可自动执行；但仍受独立的导出权限约束。
 * <p>执行结果只回传<b>精简摘要</b>（条数、是否截断），完整 CSV 通过 {@link #attachment} 以下载附件形式
 * 交给前端渲染「下载」按钮——既避免整份 CSV 撑爆模型上下文与审计，也让用户点击才保存（模型无法擅自落盘）。
 * 为控制体量，AI 侧导出上限 {@value #CAP} 行，超出置 truncated=true。
 */
@Component
@RequiredArgsConstructor
public class ExportNoticesTool implements AiTool {

    private static final int CAP = 200;
    private static final String FILE_NAME = "notices.csv";

    /** 线程级缓存：execute() 查询的数据供 attachment() 复用，避免同一请求查库两次。 */
    private static final ThreadLocal<List<DemoNotice>> CACHED_ROWS = new ThreadLocal<>();

    private final DemoNoticeService noticeService;

    @Override
    public String name() {
        return "notice_export";
    }

    @Override
    public String module() {
        return "notice";
    }

    @Override
    public String description() {
        return "按条件导出公告为 CSV（最多 " + CAP + " 行）。只读操作，可直接执行。"
                + "执行后系统会在聊天中提供「下载」按钮，你只需简短告知已导出多少条、请用户点击下载即可，无需输出 CSV 内容。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .string("keyword", "关键字，匹配标题或内容；可选")
                .integer("type", "类型筛选，可选：1通知 2公告", List.of(1, 2))
                .integer("status", "状态筛选，可选：0草稿 1已发布", List.of(0, 1))
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:notice:export";
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        // 只回传精简摘要：条数与是否截断。完整 CSV 由 attachment() 以下载附件下发，不进模型上下文/审计。
        List<DemoNotice> rows = query(args);
        CACHED_ROWS.set(rows); // 缓存供 attachment() 复用
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", rows.size());
        result.put("truncated", rows.size() >= CAP);
        result.put("file", FILE_NAME);
        result.put("note", "完整 CSV 已作为可下载文件提供给用户，请提示其点击下载按钮保存，无需在回复里输出 CSV 内容。");
        return result;
    }

    /**
     * 产出完整 CSV 下载附件。复用 execute() 缓存的查询结果（ThreadLocal），不再重复查库。
     * 前缀 UTF-8 BOM（{@code \uFEFF}），前端以 UTF-8 编码 Blob 时即为 EF BB BF，保证 Excel 双击打开中文不乱码。
     */
    @Override
    public ToolAttachment attachment(Map<String, Object> args, ToolContext ctx, Object result) {
        List<DemoNotice> rows = CACHED_ROWS.get();
        if (rows == null) {
            rows = query(args); // 兜底：缓存不存在时回退查询
        }
        CACHED_ROWS.remove(); // 用完即清，防止线程池线程复用导致泄漏
        String csv = "\uFEFF" + noticeService.toCsv(rows);
        return new ToolAttachment(FILE_NAME, "text/csv;charset=UTF-8", csv);
    }

    /** 按 keyword/type/status 取导出行（上限 CAP），execute 与 attachment 共用，保证两者口径一致。 */
    private List<DemoNotice> query(Map<String, Object> args) {
        return noticeService.list(ToolArgs.str(args, "keyword"), ToolArgs.intOrNull(args, "status"), ToolArgs.intOrNull(args, "type"), CAP);
    }
}
