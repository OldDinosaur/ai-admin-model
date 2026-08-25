package com.example.sys.module.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.sys.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * AI 工具的运行时开关配置。仅存放可后台维护的字段（启用/排序/备注）；
 * 工具的名称、描述、是否写操作、所需权限等定义以代码（{@code AiTool} 实现）为准，不落库，避免代码与库漂移。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_ai_tool")
public class SysAiTool extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 工具名，对应 AiTool.name()，唯一。 */
    private String toolName;

    /** 是否对 AI 可用 1启用 0禁用。 */
    private Integer enabled;

    private Integer sort;

    private String remark;
}
