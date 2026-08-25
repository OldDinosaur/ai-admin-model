package com.example.sys.common.interceptor;

import com.example.sys.common.context.SecurityContextHolder;
import com.example.sys.common.exception.BizException;
import com.example.sys.common.result.ResultCode;
import com.example.sys.security.LoginUser;
import com.example.sys.security.TokenService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截器：校验令牌 → 载入登录用户到上下文 → 续期。放行名单在 WebMvcConfig 配置。
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final TokenService tokenService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        // CORS 预检直接放行
        if (HttpMethod.OPTIONS.matches(request.getMethod())) {
            return true;
        }
        LoginUser loginUser = tokenService.getLoginUser(request);
        if (loginUser == null) {
            throw BizException.of(ResultCode.UNAUTHORIZED);
        }
        tokenService.refresh(loginUser);
        SecurityContextHolder.set(loginUser);
        return true;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        SecurityContextHolder.clear();
    }
}
