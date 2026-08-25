package com.example.sys.module.system.user.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.List;

/** 用户新增/编辑请求。password 仅新增时使用。tokenQuota 为 AI 对话配额，0=不限。 */
public record UserSaveReq(
        Long id,
        @NotBlank(message = "登录账号不能为空") String username,
        String password,
        String nickname,
        String email,
        String phone,
        Integer gender,
        Integer status,
        String remark,
        Long tokenQuota,
        List<Long> roleIds
) {
}
