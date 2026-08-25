package com.example.sys.module.auth.dto;

import com.example.sys.module.system.user.entity.SysUser;

import java.util.List;

/** 当前登录用户信息：基本资料 + 角色标识 + 权限标识。 */
public record UserInfoResp(SysUser user, List<String> roles, List<String> permissions) {
}
