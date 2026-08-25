package com.example.sys.module.setting.controller;

import com.example.sys.common.context.SecurityContextHolder;
import com.example.sys.common.result.R;
import com.example.sys.module.setting.service.SysUserSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 当前用户个性化设置（主题/语言/布局）。仅需登录，操作对象恒为当前用户，无越权风险。
 */
@Tag(name = "个性化设置")
@RestController
@RequestMapping("/setting")
@RequiredArgsConstructor
public class UserSettingController {

    private final SysUserSettingService settingService;

    @Operation(summary = "获取当前用户设置")
    @PostMapping
    public R<Map<String, Object>> get() {
        return R.ok(settingService.get(SecurityContextHolder.getUserId()));
    }

    @Operation(summary = "保存当前用户设置")
    @PutMapping
    public R<Void> save(@RequestBody Map<String, Object> settings) {
        settingService.save(SecurityContextHolder.getUserId(), settings);
        return R.ok();
    }
}
