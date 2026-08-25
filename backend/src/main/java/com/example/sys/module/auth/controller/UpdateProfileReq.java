package com.example.sys.module.auth.controller;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

/**
 * 更新个人资料请求。用户名和密码不在此处更新。
 */
public record UpdateProfileReq(
        @Size(max = 50, message = "昵称不能超过50个字符") String nickname,
        @Email(message = "邮箱格式不正确") String email,
        @Size(max = 20, message = "手机号不能超过20个字符") String phone,
        Integer gender
) {
}
