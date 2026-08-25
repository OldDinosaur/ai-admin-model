package com.example.sys.security;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.example.sys.common.config.AppProperties;
import com.example.sys.common.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * 会话管理：签发 JWT、在 Redis 中维护登录态（可续期、可踢人、可查在线）。
 */
@Service
@RequiredArgsConstructor
public class TokenService {

    public static final String LOGIN_KEY_PREFIX = "login:token:";

    private final RedisTemplate<String, Object> redisTemplate;
    private final JwtUtil jwtUtil;
    private final AppProperties appProperties;

    /** 创建会话并返回 JWT。 */
    public String createToken(LoginUser loginUser) {
        String uuid = IdUtil.fastSimpleUUID();
        long now = System.currentTimeMillis();
        long ttlMinutes = appProperties.getJwt().getExpireMinutes();
        loginUser.setToken(uuid);
        loginUser.setLoginTime(now);
        loginUser.setExpireTime(now + ttlMinutes * 60_000L);
        redisTemplate.opsForValue().set(key(uuid), loginUser, ttlMinutes, TimeUnit.MINUTES);
        return jwtUtil.createToken(uuid);
    }

    public LoginUser getLoginUser(HttpServletRequest request) {
        return getLoginUserByJwt(extractToken(request));
    }

    public LoginUser getLoginUserByJwt(String jwt) {
        if (StrUtil.isBlank(jwt)) {
            return null;
        }
        String uuid = jwtUtil.getLoginId(jwt);
        if (uuid == null) {
            return null;
        }
        Object obj = redisTemplate.opsForValue().get(key(uuid));
        return obj instanceof LoginUser ? (LoginUser) obj : null;
    }

    /** 滑动续期。 */
    public void refresh(LoginUser loginUser) {
        long ttlMinutes = appProperties.getJwt().getExpireMinutes();
        loginUser.setExpireTime(System.currentTimeMillis() + ttlMinutes * 60_000L);
        redisTemplate.opsForValue().set(key(loginUser.getToken()), loginUser, ttlMinutes, TimeUnit.MINUTES);
    }

    public void logout(String jwt) {
        if (StrUtil.isBlank(jwt)) {
            return;
        }
        String uuid = jwtUtil.getLoginId(jwt);
        if (uuid != null) {
            redisTemplate.delete(key(uuid));
        }
    }

    /** 按会话标识强制下线。 */
    public void forceLogout(String uuid) {
        redisTemplate.delete(key(uuid));
    }

    /** 在线用户列表。 */
    public List<LoginUser> listOnline() {
        Set<String> keys = redisTemplate.keys(LOGIN_KEY_PREFIX + "*");
        List<LoginUser> list = new ArrayList<>();
        if (keys == null) {
            return list;
        }
        for (String k : keys) {
            Object obj = redisTemplate.opsForValue().get(k);
            if (obj instanceof LoginUser lu) {
                list.add(lu);
            }
        }
        return list;
    }

    /** 从请求头中提取令牌。 */
    public String extractToken(HttpServletRequest request) {
        if (request == null) {
            return null;
        }
        String header = appProperties.getJwt().getHeader();
        String prefix = appProperties.getJwt().getPrefix();
        String value = request.getHeader(header);
        if (StrUtil.isNotBlank(value)) {
            return value.startsWith(prefix) ? value.substring(prefix.length()) : value;
        }
        return null;
    }

    private String key(String uuid) {
        return LOGIN_KEY_PREFIX + uuid;
    }
}
