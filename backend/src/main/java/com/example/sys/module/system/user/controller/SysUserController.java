package com.example.sys.module.system.user.controller;

import com.example.sys.common.annotation.Log;
import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.PageResult;
import com.example.sys.common.result.R;
import com.example.sys.module.system.user.dto.ResetPwdReq;
import com.example.sys.module.system.user.dto.UserQuery;
import com.example.sys.module.system.user.dto.UserSaveReq;
import com.example.sys.module.system.user.entity.SysUser;
import com.example.sys.module.system.user.service.SysUserService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "用户管理")
@RestController
@RequestMapping("/system/users")
@RequiredArgsConstructor
public class SysUserController {

    private final SysUserService userService;

    @Operation(summary = "分页查询")
    @RequiresPermission("system:user:list")
    @PostMapping("/page")
    public R<PageResult<SysUser>> page(@RequestBody UserQuery q) {
        Page<SysUser> page = userService.page(q.current(), q.size(), q.keyword(), q.status());
        return R.ok(PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @Operation(summary = "详情")
    @RequiresPermission("system:user:query")
    @PostMapping("/{id}")
    public R<SysUser> get(@PathVariable Long id) {
        return R.ok(userService.getById(id));
    }

    @Operation(summary = "新增")
    @RequiresPermission("system:user:add")
    @Log("用户管理-新增")
    @PostMapping
    public R<Void> create(@Valid @RequestBody UserSaveReq req) {
        userService.create(toEntity(req), req.password());
        return R.ok();
    }

    @Operation(summary = "修改")
    @RequiresPermission("system:user:edit")
    @Log("用户管理-修改")
    @PutMapping
    public R<Void> update(@Valid @RequestBody UserSaveReq req) {
        userService.update(toEntity(req));
        return R.ok();
    }

    @Operation(summary = "删除")
    @RequiresPermission("system:user:remove")
    @Log("用户管理-删除")
    @DeleteMapping("/{id}")
    public R<Void> remove(@PathVariable Long id) {
        userService.remove(id);
        return R.ok();
    }

    @Operation(summary = "重置密码")
    @RequiresPermission("system:user:resetPwd")
    @Log("用户管理-重置密码")
    @PutMapping("/{id}/password")
    public R<Void> resetPwd(@PathVariable Long id, @Valid @RequestBody ResetPwdReq req) {
        userService.resetPassword(id, req.password());
        return R.ok();
    }

    @Operation(summary = "启用/停用")
    @RequiresPermission("system:user:edit")
    @Log("用户管理-改状态")
    @PutMapping("/{id}/status")
    public R<Void> changeStatus(@PathVariable Long id, @RequestParam Integer status) {
        userService.changeStatus(id, status);
        return R.ok();
    }

    private SysUser toEntity(UserSaveReq req) {
        SysUser u = new SysUser();
        u.setId(req.id());
        u.setUsername(req.username());
        u.setNickname(req.nickname());
        u.setEmail(req.email());
        u.setPhone(req.phone());
        u.setGender(req.gender());
        u.setStatus(req.status());
        u.setRemark(req.remark());
        u.setTokenQuota(req.tokenQuota());
        u.setRoleIds(req.roleIds());
        return u;
    }
}
