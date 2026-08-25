package com.example.sys.module.ai.entity;

import com.baomidou.mybatisplus.annotation.FieldFill;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * AI 工具调用审计：记录真实发起用户、工具、参数、结果与是否 AI 发起。
 */
@Data
@TableName("sys_ai_audit")
public class SysAiAudit {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 动作归属的真实登录用户（非模型）。 */
    private Long userId;
    private Long conversationId;
    private String toolName;
    private String arguments;
    private String resultSummary;
    /** 1 成功 / 0 失败或被拒绝。 */
    private Integer status;
    private String ip;
    /** 是否由 AI 发起（本模板恒为 1）。 */
    private Integer isAiInitiated;
    /** 对话时使用的模型名称。 */
    private String model;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 操作人用户名（非表字段，分页查询时关联填充）。 */
    @TableField(exist = false)
    private String userName;
}
