package com.example.sys.module.demo.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.sys.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 业务示例实体：客户。演示「新增业务模块 → 文件导入 → AI 工具按权限接入」的完整链路。
 * 继承 {@link BaseEntity} 以自动填充创建/更新时间。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("demo_customer")
public class DemoCustomer extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 客户名称 */
    private String name;
    /** 联系人 */
    private String contactPerson;
    /** 联系电话 */
    private String phone;
    /** 邮箱 */
    private String email;
    /** 公司名称 */
    private String company;
    /** 地址 */
    private String address;
    /** 客户等级：1普通 2VIP 3战略 */
    private Integer level;
    /** 状态：0潜在 1活跃 2流失 */
    private Integer status;
    /** 备注 */
    private String remark;
}
