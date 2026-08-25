package com.example.sys.module.system.user.dto;

import jakarta.validation.constraints.NotBlank;

/** 重置密码请求。 */
public record ResetPwdReq(
        @NotBlank(message = "新密码不能为空") String password
) {
}
