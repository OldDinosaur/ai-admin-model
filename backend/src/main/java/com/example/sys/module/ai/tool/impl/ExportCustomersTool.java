package com.example.sys.module.ai.tool.impl;

import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolArgs;
import com.example.sys.module.ai.tool.ToolAttachment;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import com.example.sys.module.demo.customer.entity.DemoCustomer;
import com.example.sys.module.demo.customer.service.DemoCustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 导出客户为 CSV（只读，无需人工确认）。需要 demo:customer:export 权限。
 * <p>导出本身不改数据，故 {@link #write()} 为 false、可自动执行；但仍受独立的导出权限约束。
 * <p>执行结果只回传精简摘要，完整 CSV 通过 {@link #attachment} 以下载附件形式交给前端渲染「下载」按钮。
 * 为控制体量，AI 侧导出上限 {@value #CAP} 行，超出置 truncated=true。
 */
@Component
@RequiredArgsConstructor
public class ExportCustomersTool implements AiTool {

    private static final int CAP = 200;
    private static final String FILE_NAME = "customers.csv";

    /** 线程级缓存：execute() 查询的数据供 attachment() 复用，避免同一请求查库两次。 */
    private static final ThreadLocal<List<DemoCustomer>> CACHED_ROWS = new ThreadLocal<>();

    private final DemoCustomerService customerService;

    @Override
    public String name() {
        return "customer_export";
    }

    @Override
    public String module() {
        return "customer";
    }

    @Override
    public String description() {
        return "按条件导出客户为 CSV（最多 " + CAP + " 行）。只读操作，可直接执行。"
                + "执行后系统会在聊天中提供「下载」按钮，你只需简短告知已导出多少条、请用户点击下载即可，无需输出 CSV 内容。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .string("keyword", "关键字，匹配客户名称/联系人/公司/电话；可选")
                .integer("level", "等级筛选，可选：1普通 2VIP 3战略", List.of(1, 2, 3))
                .integer("status", "状态筛选，可选：0潜在 1活跃 2流失", List.of(0, 1, 2))
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:customer:export";
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        List<DemoCustomer> rows = query(args);
        CACHED_ROWS.set(rows);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("count", rows.size());
        result.put("truncated", rows.size() >= CAP);
        result.put("file", FILE_NAME);
        result.put("note", "完整 CSV 已作为可下载文件提供给用户，请提示其点击下载按钮保存，无需在回复里输出 CSV 内容。");
        return result;
    }

    @Override
    public ToolAttachment attachment(Map<String, Object> args, ToolContext ctx, Object result) {
        List<DemoCustomer> rows = CACHED_ROWS.get();
        if (rows == null) {
            rows = query(args);
        }
        CACHED_ROWS.remove();
        String csv = "\uFEFF" + customerService.toCsv(rows);
        return new ToolAttachment(FILE_NAME, "text/csv;charset=UTF-8", csv);
    }

    private List<DemoCustomer> query(Map<String, Object> args) {
        return customerService.list(ToolArgs.str(args, "keyword"), ToolArgs.intOrNull(args, "status"), ToolArgs.intOrNull(args, "level"), CAP);
    }
}
