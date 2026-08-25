package com.example.sys.security;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.util.HashSet;
import java.util.Set;

/**
 * 已登录用户上下文，缓存于 Redis（值序列化为 JSON）。
 * 时间统一用 epoch millis，避免 Redis JSON 反序列化 LocalDateTime 的坑。
 * ignoreUnknown：容忍派生 getter（如 isAdmin）或历史会话产生的多余字段，避免反序列化失败。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class LoginUser implements Serializable {

    private Long userId;
    private String username;
    private String nickname;

    /** 会话标识（写入 JWT，同时作为 Redis key 的一部分）。 */
    private String token;

    /** 角色标识集合，如 admin / common。 */
    private Set<String> roles = new HashSet<>();

    /** 权限标识集合，如 system:user:add；超级管理员为 *:*:*。 */
    private Set<String> permissions = new HashSet<>();

    private long loginTime;
    private long expireTime;

    private String ip;
    private String browser;
    private String os;

    /** AI 对话 Token 配额（0 = 不限制），登录时从 sys_user 加载。 */
    private long tokenQuota;
    /** AI 对话已用 Token，登录时从 sys_user 加载，对话时实时扣减。 */
    private long tokenUsed;

    @JsonIgnore
    public boolean isAdmin() {
        return roles != null && roles.contains("admin");
    }

    @JsonIgnore
    public boolean hasPermission(String perm) {
        if (permissions == null) {
            return false;
        }
        return permissions.contains("*:*:*") || permissions.contains(perm);
    }
}
