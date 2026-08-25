package com.example.sys.module.auth.dto;

/** 图形验证码响应：key 用于登录时回传，img 为 data:image base64。 */
public record CaptchaResp(String key, String img, boolean enabled) {
}
