package com.example.sys.module.system.role.dto;

/** 角色分页查询条件。current/size 在紧凑构造器兜底，复刻原 @RequestParam(defaultValue) 语义。 */
public record RoleQuery(Long current, Long size, String keyword) {
    public RoleQuery {
        if (current == null) current = 1L;
        if (size == null) size = 10L;
    }
}
