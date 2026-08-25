package com.example.sys.module.auth.controller;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * 修改密码请求。需验证旧密码。
 */
public record ChangePasswordReq(
        @NotBlank(message = "旧密码不能为空") String oldPassword,
        @NotBlank(message = "新密码不能为空")
        @Size(min = 6, max = 50, message = "新密码长度需在6-50个字符之间")
        String newPassword
) {
}
