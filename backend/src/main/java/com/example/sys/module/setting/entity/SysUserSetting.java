package com.example.sys.module.setting.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("sys_user_setting")
public class SysUserSetting {

    /** 用户ID即主键（一人一条）。 */
    @TableId(type = IdType.INPUT)
    private Long userId;

    /** 设置项 JSON 字符串（主题色/暗黑/布局/语言等）。 */
    private String settings;

    private LocalDateTime updateTime;
}
