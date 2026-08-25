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
 * 修改客户（写操作）。需要 demo:customer:edit 权限，不自动执行，须经人工确认后触发。
 * 仅更新传入的字段（局部更新）。
 */
@Component
@RequiredArgsConstructor
public class UpdateCustomerTool implements AiTool {

    private final DemoCustomerService customerService;

    @Override
    public String name() {
        return "customer_update";
    }

    @Override
    public String module() {
        return "customer";
    }

    @Override
    public String description() {
        return "修改指定 id 的客户（可改名称/联系人/电话/邮箱/公司/地址/等级/状态/备注，仅更新传入字段）。"
                + "这是写操作，执行前需要用户确认。";
    }

    @Override
    public Map<String, Object> parameters() {
        return ToolSchema.create()
                .integer("id", "要修改的客户 id，必填")
                .string("name", "新名称，可选，1-100 个字符")
                .string("contactPerson", "新联系人，可选")
                .string("phone", "新电话，可选")
                .string("email", "新邮箱，可选")
                .string("company", "新公司名称，可选")
                .string("address", "新地址，可选")
                .integer("level", "客户等级，可选：1普通 2VIP 3战略", List.of(1, 2, 3))
                .integer("status", "客户状态，可选：0潜在 1活跃 2流失", List.of(0, 1, 2))
                .string("remark", "新备注，可选")
                .required("id")
                .build();
    }

    @Override
    public String requiredPermission() {
        return "demo:customer:edit";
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

        String name = ToolArgs.str(args, "name");
        if (StrUtil.isNotBlank(name)) {
            name = name.trim();
            if (name.length() > 100) {
                throw BizException.raw("客户名称长度不能超过 100 个字符");
            }
            customer.setName(name);
        }
        if (args != null && args.containsKey("contactPerson") && args.get("contactPerson") != null) {
            customer.setContactPerson(args.get("contactPerson").toString().trim());
        }
        if (args != null && args.containsKey("phone") && args.get("phone") != null) {
            customer.setPhone(args.get("phone").toString().trim());
        }
        if (args != null && args.containsKey("email") && args.get("email") != null) {
            customer.setEmail(args.get("email").toString().trim());
        }
        if (args != null && args.containsKey("company") && args.get("company") != null) {
            customer.setCompany(args.get("company").toString().trim());
        }
        if (args != null && args.containsKey("address") && args.get("address") != null) {
            customer.setAddress(args.get("address").toString().trim());
        }
        Integer level = ToolArgs.intOrNull(args, "level");
        if (level != null) {
            customer.setLevel(level);
        }
        Integer status = ToolArgs.intOrNull(args, "status");
        if (status != null) {
            customer.setStatus(status);
        }
        if (args != null && args.containsKey("remark") && args.get("remark") != null) {
            customer.setRemark(args.get("remark").toString().trim());
        }
        customerService.save(customer);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", customer.getId());
        result.put("name", customer.getName());
        result.put("level", DemoCustomerService.levelLabel(customer.getLevel()));
        result.put("status", DemoCustomerService.statusLabel(customer.getStatus()));
        result.put("message", "客户已更新");
        return result;
    }
}
