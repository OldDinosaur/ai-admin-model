package com.example.sys.module.auth.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * 登录请求。captchaKey/captchaCode 在开启验证码时必填。
 */
public record LoginReq(
        @NotBlank(message = "用户名不能为空") String username,
        @NotBlank(message = "密码不能为空") String password,
        String captchaKey,
        String captchaCode
) {
}
