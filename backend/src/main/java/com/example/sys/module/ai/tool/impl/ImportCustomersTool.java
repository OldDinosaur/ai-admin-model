package com.example.sys.module.ai.tool.impl;

import cn.hutool.core.util.StrUtil;
import com.example.sys.common.exception.BizException;
import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolArgs;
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
 * 批量导入客户（写操作）。需要 demo:customer:add 权限，且不自动执行——必须经前端人工确认后由
 * /ai/chat/confirm 触发。
 * <p>模型以 CSV 文本形式传入多行客户数据（列：客户名称,联系人,电话,邮箱,公司,等级,状态,备注），
 * 服务端解析后批量入库；跳过名称为空的行并返回统计。
 */
@Component
@RequiredArgsConstructor
public class ImportCustomersTool implements AiTool {

    /** 单次导入上限行数，防止模型一次性塞入超大文本 */
    private static final int MAX_ROWS = 500;

    private final DemoCustomerService customerService;

    @Override
    public String name() {
        return "customer_import";
    }

    @Override
    public String module() {
        return "customer";
    }

    @Override
    public String description() {
        return "批量导入客户。通过 CSV 文本批量新增多条客户记录（最多 " + MAX_ROWS + " 行）。"
                + "CSV 每行一条客户，列顺序：客户名称,联系人,电话,邮箱,公司,等级,状态,备注；"
                + "等级取值：普通/VIP/战略 或 1/2/3；状态取值：潜在/活跃/流失 或 0/1/2；"
                + "客户名称必填，其余列可留空。这是写操作，执行前需要用户确认。"
                + "请用三引号字符串组织 CSV 内容，不要输出表头。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .string("csvText", "CSV 文本内容（不含表头），每行一条客户，列顺序：客户名称,联系人,电话,邮箱,公司,等级,状态,备注；客户名称必填")
                .required("csvText")
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:customer:add";
    }

    @Override
    public boolean write() {
        return true;
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        String csvText = ToolArgs.str(args, "csvText");
        if (StrUtil.isBlank(csvText)) {
            throw BizException.raw("缺少有效的 csvText 参数");
        }
        // 先解析，看看有多少行
        List<DemoCustomer> rows = customerService.parseCsvText(csvText, false);
        // 过滤掉名称为空的行，统计有效行数
        List<DemoCustomer> valid = rows.stream()
                .filter(c -> StrUtil.isNotBlank(c.getName()))
                .toList();
        if (valid.size() > MAX_ROWS) {
            throw BizException.raw("单次导入最多 " + MAX_ROWS + " 行，当前 " + valid.size() + " 行");
        }
        int success = customerService.importBatch(valid);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", valid.size());
        result.put("success", success);
        result.put("skipped", rows.size() - success);
        result.put("message", "客户批量导入完成");
        return result;
    }
}