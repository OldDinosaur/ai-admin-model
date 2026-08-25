package com.example.sys.module.monitor.dto;

/** 登录日志分页查询条件。current/size 在紧凑构造器兜底，复刻原 @RequestParam(defaultValue) 语义。 */
public record LoginLogQuery(Long current, Long size, String username, Integer status) {
    public LoginLogQuery {
        if (current == null) current = 1L;
        if (size == null) size = 10L;
    }
}
