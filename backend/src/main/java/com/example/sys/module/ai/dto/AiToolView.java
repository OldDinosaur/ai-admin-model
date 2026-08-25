package com.example.sys.module.ai.dto;

/**
 * AI 工具管理页的展示视图：合并【代码定义】(name/description/module/write/requiredPermission)
 * 与【库中开关配置】(enabled/sort/remark)。write 与 requiredPermission 只读展示，不可经接口修改。
 */
public record AiToolView(
        String name,
        String description,
        String module,
        String requiredPermission,
        boolean write,
        Integer enabled,
        Integer sort,
        String remark
) {
}
