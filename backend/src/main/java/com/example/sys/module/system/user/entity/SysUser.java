package com.example.sys.module.system.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.sys.common.entity.BaseEntity;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_user")
public class SysUser extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    /** 密码永不序列化到响应。 */
    @JsonIgnore
    private String password;

    private String nickname;
    private String avatar;
    private String email;
    private String phone;
    private Integer gender;
    private Integer status;
    private String remark;

    /** AI 对话 Token 配额（0 = 不限制）。 */
    private Long tokenQuota;
    /** AI 对话已用 Token。 */
    private Long tokenUsed;

    @TableLogic
    @TableField(select = false)
    private Integer deleted;

    /** 关联角色ID（非表字段，用于回显/保存）。 */
    @TableField(exist = false)
    private List<Long> roleIds;
}
