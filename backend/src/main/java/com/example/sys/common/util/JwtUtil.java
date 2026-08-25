package com.example.sys.common.util;

import com.example.sys.common.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

/**
 * JWT 工具。令牌只携带会话标识（loginId），真正的用户信息缓存在 Redis。
 */
@Slf4j
@Component
public class JwtUtil {

    private final AppProperties appProperties;
    private SecretKey key;

    public JwtUtil(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    @PostConstruct
    public void init() {
        byte[] bytes = appProperties.getJwt().getSecret().getBytes(StandardCharsets.UTF_8);
        this.key = Keys.hmacShaKeyFor(bytes);
    }

    /** 生成令牌，subject = 会话标识。 */
    public String createToken(String loginId) {
        long now = System.currentTimeMillis();
        Date exp = new Date(now + appProperties.getJwt().getExpireMinutes() * 60_000L);
        return Jwts.builder()
                .subject(loginId)
                .issuedAt(new Date(now))
                .expiration(exp)
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /** 解析出会话标识；令牌无效/过期返回 null。 */
    public String getLoginId(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();
            return claims.getSubject();
        } catch (Exception e) {
            log.debug("JWT 解析失败: {}", e.getMessage());
            return null;
        }
    }
}
