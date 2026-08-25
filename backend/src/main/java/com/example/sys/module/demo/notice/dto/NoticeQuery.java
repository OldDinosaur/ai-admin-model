package com.example.sys.module.demo.notice.dto;

/** 公告分页/导出查询条件。current/size 在紧凑构造器兜底，复刻原 @RequestParam(defaultValue) 语义。 */
public record NoticeQuery(Long current, Long size, String keyword, Integer status, Integer type) {
    public NoticeQuery {
        if (current == null) current = 1L;
        if (size == null) size = 10L;
    }
}
