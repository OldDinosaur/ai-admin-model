package com.example.sys.module.demo.notice.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.example.sys.common.entity.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * 业务示例实体：公告。演示「新增业务模块 → 前端列表页 → AI 工具按权限接入」的完整链路。
 * 继承 {@link BaseEntity} 以自动填充创建/更新时间。
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("demo_notice")
public class DemoNotice extends BaseEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 标题 */
    private String title;
    /** 内容 */
    private String content;
    /** 类型：1通知 2公告 */
    private Integer type;
    /** 状态：0草稿 1已发布 */
    private Integer status;
}
