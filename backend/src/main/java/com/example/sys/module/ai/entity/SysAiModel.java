package com.example.sys.module.ai.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.sys.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

/**
 * AI 模型配置。base_url/api_key/model/system_prompt 等全部可后台维护，支持切换与默认。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_ai_model")
public class SysAiModel extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    /** 协议，默认 openai（OpenAI 兼容）。 */
    private String provider;
    private String baseUrl;
    /** API Key；对外返回时脱敏。 */
    private String apiKey;
    private String model;
    private BigDecimal temperature;
    private Integer maxTokens;
    /** 系统提示（含安全护栏）。 */
    private String systemPrompt;
    private Integer enabled;
    private Integer isDefault;
    private Integer sort;
}
