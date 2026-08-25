package com.example.sys.module.system.role.controller;

import com.example.sys.common.annotation.Log;
import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.PageResult;
import com.example.sys.common.result.R;
import com.example.sys.module.system.role.dto.RoleQuery;
import com.example.sys.module.system.role.entity.SysRole;
import com.example.sys.module.system.role.service.SysRoleService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "角色管理")
@RestController
@RequestMapping("/system/roles")
@RequiredArgsConstructor
public class SysRoleController {

    private final SysRoleService roleService;

    @Operation(summary = "分页查询")
    @RequiresPermission("system:role:list")
    @PostMapping("/page")
    public R<PageResult<SysRole>> page(@RequestBody RoleQuery q) {
        Page<SysRole> page = roleService.page(q.current(), q.size(), q.keyword());
        return R.ok(PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @Operation(summary = "全部角色(下拉用)")
    @RequiresPermission({"system:role:list", "system:user:list"})
    @PostMapping("/all")
    public R<List<SysRole>> all() {
        return R.ok(roleService.listAll());
    }

    @Operation(summary = "详情(含菜单ID)")
    @RequiresPermission("system:role:query")
    @PostMapping("/{id}")
    public R<SysRole> get(@PathVariable Long id) {
        return R.ok(roleService.getById(id));
    }

    @Operation(summary = "新增")
    @RequiresPermission("system:role:add")
    @Log("角色管理-新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody SysRole role) {
        role.setId(null);
        roleService.save(role);
        return R.ok();
    }

    @Operation(summary = "修改")
    @RequiresPermission("system:role:edit")
    @Log("角色管理-修改")
    @PutMapping
    public R<Void> update(@Valid @RequestBody SysRole role) {
        roleService.save(role);
        return R.ok();
    }

    @Operation(summary = "删除")
    @RequiresPermission("system:role:remove")
    @Log("角色管理-删除")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        roleService.remove(id);
        return R.ok();
    }
}
