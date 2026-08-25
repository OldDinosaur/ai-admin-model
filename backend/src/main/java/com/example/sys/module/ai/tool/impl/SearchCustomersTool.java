package com.example.sys.module.ai.tool.impl;

import com.example.sys.module.ai.tool.AiTool;
import com.example.sys.module.ai.tool.ToolArgs;
import com.example.sys.module.ai.tool.ToolContext;
import com.example.sys.module.ai.tool.ToolSchema;
import com.example.sys.module.demo.customer.entity.DemoCustomer;
import com.example.sys.module.demo.customer.entity.DemoCustomerAttachment;
import com.example.sys.module.demo.customer.service.DemoCustomerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 按条件搜索客户（只读）。需要 demo:customer:list 权限——与「客户管理」列表页同权限点，
 * 由 ToolExecutor 按当前登录用户重鉴权：无该权限的用户提问也拿不到数据。
 */
@Component
@RequiredArgsConstructor
public class SearchCustomersTool implements AiTool {

    private static final int LIMIT = 20;
    private static final DateTimeFormatter DTF = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final DemoCustomerService customerService;

    @Override
    public String name() {
        return "customer_search";
    }

    @Override
    public String module() {
        return "customer";
    }

    @Override
    public String description() {
        return "按关键字/等级/状态搜索客户，返回列表（最多 20 条，含名称/联系人/电话/公司/等级/状态及附件清单），用于分析或后续操作前的查证。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .string("keyword", "搜索关键字，匹配客户名称/联系人/公司/电话；可选")
                .integer("level", "等级筛选，可选：1普通 2VIP 3战略", List.of(1, 2, 3))
                .integer("status", "状态筛选，可选：0潜在 1活跃 2流失", List.of(0, 1, 2))
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:customer:list";
    }

    @Override
    public Object execute(Map<String, Object> args, ToolContext ctx) {
        String keyword = ToolArgs.str(args, "keyword");
        Integer level = ToolArgs.intOrNull(args, "level");
        Integer status = ToolArgs.intOrNull(args, "status");

        List<DemoCustomer> rows = customerService.list(keyword, status, level, LIMIT);
        List<Map<String, Object>> list = new ArrayList<>();
        for (DemoCustomer c : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("id", c.getId());
            item.put("name", c.getName());
            item.put("contactPerson", c.getContactPerson());
            item.put("phone", c.getPhone());
            item.put("email", c.getEmail());
            item.put("company", c.getCompany());
            item.put("level", DemoCustomerService.levelLabel(c.getLevel()));
            item.put("status", DemoCustomerService.statusLabel(c.getStatus()));
            item.put("createTime", c.getCreateTime() == null ? "" : c.getCreateTime().format(DTF));
            // 附件清单：每个客户附带其附件文件信息，便于 AI 分析客户资料
            item.put("attachments", buildAttachments(c.getId()));
            list.add(item);
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("total", list.size());
        result.put("customers", list);
        return result;
    }

    /** 构建某客户的附件列表（文件名/大小/类型/路径）。 */
    private List<Map<String, Object>> buildAttachments(Long customerId) {
        List<Map<String, Object>> list = new ArrayList<>();
        if (customerId == null) {
            return list;
        }
        for (DemoCustomerAttachment att : customerService.listAttachments(customerId)) {
            Map<String, Object> a = new LinkedHashMap<>();
            a.put("id", att.getId());
            a.put("fileName", att.getFileName());
            a.put("fileSize", att.getFileSize());
            a.put("mimeType", att.getMimeType());
            a.put("filePath", att.getFilePath());
            a.put("createTime", att.getCreateTime() == null ? "" : att.getCreateTime().format(DTF));
            list.add(a);
        }
        return list;
    }
}
