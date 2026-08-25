package com.example.sys.module.auth.controller;

import com.example.sys.common.result.R;
import com.example.sys.module.auth.dto.CaptchaResp;
import com.example.sys.module.auth.dto.LoginReq;
import com.example.sys.module.auth.dto.LoginResp;
import com.example.sys.module.auth.dto.UserInfoResp;
import com.example.sys.module.auth.service.AuthService;
import com.example.sys.module.system.menu.entity.SysMenu;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "认证")
@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @Operation(summary = "获取图形验证码")
    @GetMapping("/captcha")
    public R<CaptchaResp> captcha() {
        return R.ok(authService.captcha());
    }

    @Operation(summary = "登录")
    @PostMapping("/login")
    public R<LoginResp> login(@Valid @RequestBody LoginReq req, HttpServletRequest request) {
        return R.ok(authService.login(req, request));
    }

    @Operation(summary = "当前用户信息(含角色/权限)")
    @PostMapping("/getInfo")
    public R<UserInfoResp> getInfo() {
        return R.ok(authService.getInfo());
    }

    @Operation(summary = "当前用户可访问的动态路由")
    @PostMapping("/getRouters")
    public R<List<SysMenu>> getRouters() {
        return R.ok(authService.getRouters());
    }

    @Operation(summary = "登出")
    @PostMapping("/logout")
    public R<Void> logout(HttpServletRequest request) {
        authService.logout(request);
        return R.ok();
    }
}
