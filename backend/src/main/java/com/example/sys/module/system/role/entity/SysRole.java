package com.example.sys.module.system.role.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.sys.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("sys_role")
public class SysRole extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;
    private String code;
    private Integer sort;
    private Integer status;
    private Integer dataScope;
    private String remark;

    @TableLogic
    @TableField(select = false)
    private Integer deleted;

    /** 关联菜单ID（非表字段，用于回显/保存权限）。 */
    @TableField(exist = false)
    private List<Long> menuIds;
}
