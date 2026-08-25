package com.example.sys.module.i18n.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("sys_i18n")
public class SysI18n {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 语言 zh-CN / en-US */
    private String lang;
    private String msgKey;
    private String msgValue;
    private String module;
    private String remark;
}
