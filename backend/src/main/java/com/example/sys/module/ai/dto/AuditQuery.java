package com.example.sys.module.ai.dto;

/** AI 调用审计分页查询条件。current/size 在紧凑构造器兜底，复刻原 @RequestParam(defaultValue) 语义。 */
public record AuditQuery(Long current, Long size, String toolName, Integer status,
                          String userName, Long conversationId, String startTime, String endTime) {
    public AuditQuery {
        if (current == null) current = 1L;
        if (size == null) size = 10L;
    }
}
