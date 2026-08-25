package com.example.sys.common.aspect;

import com.example.sys.common.annotation.RequiresPermission;
import com.example.sys.common.context.SecurityContextHolder;
import com.example.sys.common.exception.BizException;
import com.example.sys.common.result.ResultCode;
import com.example.sys.security.LoginUser;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

import java.util.Arrays;

/**
 * 权限校验切面：服务端强制，前端隐藏按钮仅是体验，边界在此。
 */
@Aspect
@Component
public class PermissionAspect {

    @Before("@annotation(requiresPermission)")
    public void check(RequiresPermission requiresPermission) {
        LoginUser user = SecurityContextHolder.getRequired();
        if (user.isAdmin()) {
            return;
        }
        String[] required = requiresPermission.value();
        boolean pass = Arrays.stream(required).anyMatch(user::hasPermission);
        if (!pass) {
            throw BizException.of(ResultCode.FORBIDDEN);
        }
    }
}
