package com.example.sys.module.demo.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.sys.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 客户附件。每条记录对应一个上传到服务器的文件，通过 customerId 关联客户。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("demo_customer_attachment")
public class DemoCustomerAttachment extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联客户 ID */
    private Long customerId;
    /** 原始文件名 */
    private String fileName;
    /** 存储路径（相对 uploads 目录） */
    private String filePath;
    /** 文件大小（字节） */
    private Long fileSize;
    /** MIME 类型 */
    private String mimeType;
}
