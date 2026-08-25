package com.example.sys.common.context;

import com.example.sys.common.exception.BizException;
import com.example.sys.common.result.ResultCode;
import com.example.sys.security.LoginUser;

/**
 * 当前请求的登录用户上下文（ThreadLocal）。由 AuthInterceptor 写入、清理。
 */
public final class SecurityContextHolder {

    private static final ThreadLocal<LoginUser> HOLDER = new ThreadLocal<>();

    private SecurityContextHolder() {
    }

    public static void set(LoginUser user) {
        HOLDER.set(user);
    }

    public static LoginUser get() {
        return HOLDER.get();
    }

    /** 获取当前用户，未登录则抛 401。 */
    public static LoginUser getRequired() {
        LoginUser user = HOLDER.get();
        if (user == null) {
            throw BizException.of(ResultCode.UNAUTHORIZED);
        }
        return user;
    }

    public static Long getUserId() {
        return getRequired().getUserId();
    }

    public static void clear() {
        HOLDER.remove();
    }
}
