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
 * 新建客户（写操作）。需要 demo:customer:add 权限，且不自动执行——必须经前端人工确认后由
 * /ai/chat/confirm 触发。
 */
@Component
@RequiredArgsConstructor
public class CreateCustomerTool implements AiTool {

    private final DemoCustomerService customerService;

    @Override
    public String name() {
        return "customer_create";
    }

    @Override
    public String module() {
        return "customer";
    }

    @Override
    public String description() {
        return "新建一条客户记录。这是写操作，执行前需要用户确认。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .string("name", "客户名称，必填，1-100 个字符")
                .string("contactPerson", "联系人，可选")
                .string("phone", "联系电话，可选")
                .string("email", "邮箱，可选")
                .string("company", "公司名称，可选")
                .string("address", "地址，可选")
                .integer("level", "客户等级，可选：1普通 2VIP 3战略；不填默认 1", List.of(1, 2, 3))
                .integer("status", "客户状态，可选：0潜在 1活跃 2流失；不填默认 0", List.of(0, 1, 2))
                .string("remark", "备注，可选")
                .required("name")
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
        String name = ToolArgs.str(args, "name");
        if (StrUtil.isBlank(name)) {
            throw BizException.raw("缺少有效的 name 参数");
        }
        name = name.trim();
        if (name.length() > 100) {
            throw BizException.raw("客户名称长度不能超过 100 个字符");
        }

        DemoCustomer customer = new DemoCustomer();
        customer.setName(name);
        customer.setContactPerson(StrUtil.nullToEmpty(ToolArgs.str(args, "contactPerson")).trim());
        customer.setPhone(StrUtil.nullToEmpty(ToolArgs.str(args, "phone")).trim());
        customer.setEmail(StrUtil.nullToEmpty(ToolArgs.str(args, "email")).trim());
        customer.setCompany(StrUtil.nullToEmpty(ToolArgs.str(args, "company")).trim());
        customer.setAddress(StrUtil.nullToEmpty(ToolArgs.str(args, "address")).trim());
        customer.setLevel(parseLevel(args.get("level")));
        customer.setStatus(parseStatus(args.get("status")));
        customer.setRemark(StrUtil.nullToEmpty(ToolArgs.str(args, "remark")).trim());
        customerService.save(customer);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", customer.getId());
        result.put("name", customer.getName());
        result.put("level", DemoCustomerService.levelLabel(customer.getLevel()));
        result.put("status", DemoCustomerService.statusLabel(customer.getStatus()));
        result.put("message", "客户已创建");
        return result;
    }

    private Integer parseLevel(Object v) {
        if (v == null) return 1;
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
        return (t == 2 || t == 3) ? t : 1;
    }

    private Integer parseStatus(Object v) {
        if (v == null) return 0;
        int t;
        if (v instanceof Number n) {
            t = n.intValue();
        } else {
            try {
                t = Integer.parseInt(v.toString().trim());
            } catch (NumberFormatException e) {
                return 0;
            }
        }
        return (t == 1 || t == 2) ? t : 0;
    }
}
