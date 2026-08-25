package com.example.sys.common.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 权限校验注解。标注在 Controller 方法上，拥有任一权限即放行；超级管理员(*:*:*)恒放行。
 * 例：{@code @RequiresPermission("system:user:add")}
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresPermission {

    /** 需要的权限标识（满足其一即可）。 */
    String[] value();
}
