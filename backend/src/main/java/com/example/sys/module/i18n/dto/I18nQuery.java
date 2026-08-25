package com.example.sys.module.i18n.dto;

/** 国际化文案分页查询条件。current/size 在紧凑构造器兜底，复刻原 @RequestParam(defaultValue) 语义。 */
public record I18nQuery(Long current, Long size, String lang, String keyword) {
    public I18nQuery {
        if (current == null) current = 1L;
        if (size == null) size = 10L;
    }
}
