package com.example.sys.module.ai.dto;

/** AI 模型分页查询条件。current/size 在紧凑构造器兜底，复刻原 @RequestParam(defaultValue) 语义。 */
public record ModelQuery(Long current, Long size, String keyword) {
    public ModelQuery {
        if (current == null) current = 1L;
        if (size == null) size = 10L;
    }
}
