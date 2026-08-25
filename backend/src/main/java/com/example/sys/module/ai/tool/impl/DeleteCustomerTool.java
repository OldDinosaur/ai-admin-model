package com.example.sys.module.ai.tool.impl;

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
import java.util.Map;

/**
 * 删除客户（写操作）。需要 demo:customer:remove 权限，不自动执行，须经人工确认后触发。
 * 执行前先按 id 读回并回显名称，便于确认对象无误（物理删除，不可恢复）。
 */
@Component
@RequiredArgsConstructor
public class DeleteCustomerTool implements AiTool {

    private final DemoCustomerService customerService;

    @Override
    public String name() {
        return "customer_delete";
    }

    @Override
    public String module() {
        return "customer";
    }

    @Override
    public String description() {
        return "删除指定 id 的客户（物理删除，不可恢复）。这是写操作，执行前需要用户确认。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .integer("id", "要删除的客户 id，必填")
                .required("id")
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:customer:remove";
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
        DemoCustomer customer = customerService.getById(id);
        if (customer == null) {
            throw BizException.raw("客户不存在：id=" + id);
        }
        customerService.remove(id);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", id);
        result.put("name", customer.getName());
        result.put("message", "客户已删除");
        return result;
    }
}
