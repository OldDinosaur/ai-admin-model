package com.example.sys.module.monitor.controller;

import com.example.sys.common.annotation.Log;
import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.result.PageResult;
import com.example.sys.common.result.R;
import com.example.sys.module.monitor.dto.LoginLogQuery;
import com.example.sys.module.monitor.dto.OnlineQuery;
import com.example.sys.module.monitor.dto.OnlineUser;
import com.example.sys.module.monitor.dto.OperLogQuery;
import com.example.sys.module.monitor.entity.SysLoginLog;
import com.example.sys.module.monitor.entity.SysOperLog;
import com.example.sys.module.monitor.service.MonitorService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "系统监控")
@RestController
@RequestMapping("/monitor")
@RequiredArgsConstructor
public class MonitorController {

    private final MonitorService monitorService;

    @Operation(summary = "在线用户列表")
    @RequiresPermission("monitor:online:list")
    @PostMapping("/online")
    public R<List<OnlineUser>> online(@RequestBody(required = false) OnlineQuery q) {
        return R.ok(monitorService.onlineUsers(q == null ? null : q.keyword()));
    }

    @Operation(summary = "强制下线")
    @RequiresPermission("monitor:online:forceLogout")
    @Log("在线用户-强退")
    @DeleteMapping("/online/{token}")
    public R<Void> forceLogout(@PathVariable String token) {
        monitorService.forceLogout(token);
        return R.ok();
    }

    @Operation(summary = "登录日志")
    @RequiresPermission("monitor:loginlog:list")
    @PostMapping("/login-logs")
    public R<PageResult<SysLoginLog>> loginLogs(@RequestBody LoginLogQuery q) {
        Page<SysLoginLog> page = monitorService.loginLogPage(q.current(), q.size(), q.username(), q.status());
        return R.ok(PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }

    @Operation(summary = "操作日志")
    @RequiresPermission("monitor:operlog:list")
    @PostMapping("/oper-logs")
    public R<PageResult<SysOperLog>> operLogs(@RequestBody OperLogQuery q) {
        Page<SysOperLog> page = monitorService.operLogPage(q.current(), q.size(), q.title(), q.status());
        return R.ok(PageResult.of(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize()));
    }
}
