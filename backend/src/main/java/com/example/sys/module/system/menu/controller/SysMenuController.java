package com.example.sys.module.system.menu.controller;

import com.example.sys.common.annotation.Log;
import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.R;
import com.example.sys.module.system.menu.entity.SysMenu;
import com.example.sys.module.system.menu.service.SysMenuService;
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

@Tag(name = "菜单管理")
@RestController
@RequestMapping("/system/menus")
@RequiredArgsConstructor
public class SysMenuController {

    private final SysMenuService menuService;

    @Operation(summary = "菜单树(含按钮)")
    @RequiresPermission("system:menu:list")
    @PostMapping("/tree")
    public R<List<SysMenu>> tree() {
        return R.ok(menuService.treeAll());
    }

    @Operation(summary = "全部菜单(扁平, 分配权限用)")
    @RequiresPermission({"system:menu:list", "system:role:query"})
    @PostMapping("/list")
    public R<List<SysMenu>> list() {
        return R.ok(menuService.listAll());
    }

    @Operation(summary = "详情")
    @RequiresPermission("system:menu:query")
    @PostMapping("/{id}")
    public R<SysMenu> get(@PathVariable Long id) {
        return R.ok(menuService.getById(id));
    }

    @Operation(summary = "新增")
    @RequiresPermission("system:menu:add")
    @Log("菜单管理-新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody SysMenu menu) {
        menu.setId(null);
        menuService.save(menu);
        return R.ok();
    }

    @Operation(summary = "修改")
    @RequiresPermission("system:menu:edit")
    @Log("菜单管理-修改")
    @PutMapping
    public R<Void> update(@Valid @RequestBody SysMenu menu) {
        menuService.save(menu);
        return R.ok();
    }

    @Operation(summary = "删除")
    @RequiresPermission("system:menu:remove")
    @Log("菜单管理-删除")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        menuService.remove(id);
        return R.ok();
    }
}
