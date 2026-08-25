package com.example.sys.module.system.user.dto;

/** 用户分页查询条件。current/size 在紧凑构造器兜底，复刻原 @RequestParam(defaultValue) 语义。 */
public record UserQuery(Long current, Long size, String keyword, Integer status) {
    public UserQuery {
        if (current == null) current = 1L;
        if (size == null) size = 10L;
    }
}
