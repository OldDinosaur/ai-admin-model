-- ============================================================
--  sys_template — 建库建表脚本 (MySQL 8.0+)
--  字符集 utf8mb4 / InnoDB
--  可通过 docker-compose 首次启动自动执行，或手动 source 导入
-- ============================================================

CREATE DATABASE IF NOT EXISTS `sys_template`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_general_ci;

USE `sys_template`;

SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

-- ---------------------------------------------------------
-- 用户
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username`    VARCHAR(50)  NOT NULL COMMENT '登录账号',
  `password`    VARCHAR(100) NOT NULL COMMENT '密码(BCrypt)；种子数据用 __INIT__ 占位，首启由后端初始化',
  `nickname`    VARCHAR(50)  NOT NULL DEFAULT '' COMMENT '昵称',
  `avatar`      VARCHAR(255) NOT NULL DEFAULT '' COMMENT '头像URL',
  `email`       VARCHAR(100) NOT NULL DEFAULT '' COMMENT '邮箱',
  `phone`       VARCHAR(20)  NOT NULL DEFAULT '' COMMENT '手机号',
  `gender`      TINYINT      NOT NULL DEFAULT 0 COMMENT '性别 0未知 1男 2女',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0停用',
  `remark`      VARCHAR(500) NOT NULL DEFAULT '' COMMENT '备注',
  `token_quota` BIGINT      NOT NULL DEFAULT 0 COMMENT 'AI对话Token配额(0=不限)',
  `token_used`  BIGINT      NOT NULL DEFAULT 0 COMMENT 'AI对话已用Token',
  `create_time` DATETIME     NULL DEFAULT NULL COMMENT '创建时间',
  `update_time` DATETIME     NULL DEFAULT NULL COMMENT '更新时间',
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除 0未删 1已删',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户表';

-- ---------------------------------------------------------
-- 角色
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_role`;
CREATE TABLE `sys_role` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name`        VARCHAR(50)  NOT NULL COMMENT '角色名称',
  `code`        VARCHAR(50)  NOT NULL COMMENT '角色标识(如 admin)',
  `sort`        INT          NOT NULL DEFAULT 0 COMMENT '显示顺序',
  `status`      TINYINT      NOT NULL DEFAULT 1 COMMENT '状态 1正常 0停用',
  `data_scope`  TINYINT      NOT NULL DEFAULT 1 COMMENT '数据范围 1全部(预留)',
  `remark`      VARCHAR(500) NOT NULL DEFAULT '' COMMENT '备注',
  `create_time` DATETIME     NULL DEFAULT NULL,
  `update_time` DATETIME     NULL DEFAULT NULL,
  `deleted`     TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_code` (`code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色表';

-- ---------------------------------------------------------
-- 菜单 / 权限点 (M 目录 / C 菜单 / F 按钮)
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_menu`;
CREATE TABLE `sys_menu` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
  `parent_id`   BIGINT       NOT NULL DEFAULT 0 COMMENT '父菜单ID，0为根',
  `name`        VARCHAR(50)  NOT NULL COMMENT '菜单名称(默认中文，i18n_key 优先)',
  `type`        CHAR(1)      NOT NULL COMMENT '类型 M目录 C菜单 F按钮',
  `path`        VARCHAR(200) NOT NULL DEFAULT '' COMMENT '路由地址',
  `component`   VARCHAR(255) NOT NULL DEFAULT '' COMMENT '前端组件路径',
  `perms`       VARCHAR(100) NOT NULL DEFAULT '' COMMENT '权限标识(如 system:user:add)',
  `icon`        VARCHAR(100) NOT NULL DEFAULT '' COMMENT '图标',
  `sort`        INT          NOT NULL DEFAULT 0 COMMENT '显示顺序',
  `visible`     TINYINT      NOT NULL DEFAULT 1 COMMENT '是否显示 1显示 0隐藏',
  `keep_alive`  TINYINT      NOT NULL DEFAULT 1 COMMENT '是否缓存 1是 0否',
  `i18n_key`    VARCHAR(100) NOT NULL DEFAULT '' COMMENT '国际化 key，前端优先用它取标题',
  `create_time` DATETIME     NULL DEFAULT NULL,
  `update_time` DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='菜单权限表';

-- ---------------------------------------------------------
-- 用户-角色 / 角色-菜单 关联
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_user_role`;
CREATE TABLE `sys_user_role` (
  `user_id` BIGINT NOT NULL,
  `role_id` BIGINT NOT NULL,
  PRIMARY KEY (`user_id`, `role_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户角色关联';

DROP TABLE IF EXISTS `sys_role_menu`;
CREATE TABLE `sys_role_menu` (
  `role_id` BIGINT NOT NULL,
  `menu_id` BIGINT NOT NULL,
  PRIMARY KEY (`role_id`, `menu_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='角色菜单关联';

-- ---------------------------------------------------------
-- 登录日志 / 操作日志
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_login_log`;
CREATE TABLE `sys_login_log` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `username`   VARCHAR(50)  NOT NULL DEFAULT '',
  `ip`         VARCHAR(64)  NOT NULL DEFAULT '',
  `location`   VARCHAR(128) NOT NULL DEFAULT '',
  `browser`    VARCHAR(128) NOT NULL DEFAULT '',
  `os`         VARCHAR(128) NOT NULL DEFAULT '',
  `status`     TINYINT      NOT NULL DEFAULT 1 COMMENT '1成功 0失败',
  `msg`        VARCHAR(255) NOT NULL DEFAULT '',
  `login_time` DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_login_time` (`login_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录日志';

DROP TABLE IF EXISTS `sys_oper_log`;
CREATE TABLE `sys_oper_log` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `title`          VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '模块标题',
  `method`         VARCHAR(255) NOT NULL DEFAULT '' COMMENT '方法',
  `request_method` VARCHAR(16)  NOT NULL DEFAULT '' COMMENT 'HTTP方法',
  `oper_name`      VARCHAR(50)  NOT NULL DEFAULT '' COMMENT '操作人',
  `oper_url`       VARCHAR(255) NOT NULL DEFAULT '',
  `oper_ip`        VARCHAR(64)  NOT NULL DEFAULT '',
  `oper_param`     TEXT         NULL COMMENT '请求参数',
  `json_result`    TEXT         NULL COMMENT '返回结果',
  `status`         TINYINT      NOT NULL DEFAULT 1 COMMENT '1正常 0异常',
  `error_msg`      VARCHAR(2000) NOT NULL DEFAULT '',
  `oper_time`      DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_oper_time` (`oper_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='操作日志';

-- ---------------------------------------------------------
-- 用户个性化设置 (主题 / 语言 / 布局)
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_user_setting`;
CREATE TABLE `sys_user_setting` (
  `user_id`     BIGINT   NOT NULL COMMENT '用户ID',
  `settings`    TEXT     NULL COMMENT '设置(JSON字符串)',
  `update_time` DATETIME NULL DEFAULT NULL,
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户个性化设置';

-- ---------------------------------------------------------
-- 国际化文案 (后台可维护，供前端动态加载)
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_i18n`;
CREATE TABLE `sys_i18n` (
  `id`        BIGINT       NOT NULL AUTO_INCREMENT,
  `lang`      VARCHAR(20)  NOT NULL COMMENT '语言 zh-CN / en-US',
  `msg_key`   VARCHAR(200) NOT NULL COMMENT '文案键',
  `msg_value` VARCHAR(1000) NOT NULL DEFAULT '' COMMENT '文案值',
  `module`    VARCHAR(50)  NOT NULL DEFAULT 'common' COMMENT '所属模块',
  `remark`    VARCHAR(255) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_lang_key` (`lang`, `msg_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='国际化文案';

-- ---------------------------------------------------------
-- AI 模型配置 (可切换 / 可配置)
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_ai_model`;
CREATE TABLE `sys_ai_model` (
  `id`            BIGINT       NOT NULL AUTO_INCREMENT,
  `name`          VARCHAR(64)  NOT NULL COMMENT '展示名称',
  `provider`      VARCHAR(32)  NOT NULL DEFAULT 'openai' COMMENT '协议(openai兼容)',
  `base_url`      VARCHAR(255) NOT NULL COMMENT '接口基址',
  `api_key`       VARCHAR(255) NOT NULL DEFAULT '' COMMENT 'API Key(生产建议加密存储)',
  `model`         VARCHAR(100) NOT NULL COMMENT '模型名',
  `temperature`   DECIMAL(3,2) NOT NULL DEFAULT 0.70,
  `max_tokens`    INT          NOT NULL DEFAULT 2048,
  `system_prompt` TEXT         NULL COMMENT '系统提示(含安全护栏)',
  `enabled`       TINYINT      NOT NULL DEFAULT 1 COMMENT '是否启用',
  `is_default`    TINYINT      NOT NULL DEFAULT 0 COMMENT '是否默认(全局唯一)',
   `sort`          INT          NOT NULL DEFAULT 0,
   `create_time`   DATETIME     NULL DEFAULT NULL,
  `update_time`   DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI模型配置';

-- ---------------------------------------------------------
-- AI 会话 / 消息 / 审计
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_ai_conversation`;
CREATE TABLE `sys_ai_conversation` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`     BIGINT       NOT NULL,
  `title`       VARCHAR(128) NOT NULL DEFAULT '新会话',
  `model_id`    BIGINT       NULL,
  `create_time` DATETIME     NULL DEFAULT NULL,
  `update_time` DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI会话';

DROP TABLE IF EXISTS `sys_ai_message`;
CREATE TABLE `sys_ai_message` (
  `id`              BIGINT     NOT NULL AUTO_INCREMENT,
  `conversation_id` BIGINT     NOT NULL,
  `role`            VARCHAR(20) NOT NULL COMMENT 'user/assistant/tool/system',
  `content`         MEDIUMTEXT NULL,
  `tokens`          INT        NOT NULL DEFAULT 0,
  `create_time`     DATETIME   NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_conversation` (`conversation_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI消息';

DROP TABLE IF EXISTS `sys_ai_audit`;
CREATE TABLE `sys_ai_audit` (
  `id`               BIGINT       NOT NULL AUTO_INCREMENT,
  `user_id`          BIGINT       NOT NULL COMMENT '发起动作归属的真实用户',
  `conversation_id`  BIGINT       NULL,
  `tool_name`        VARCHAR(64)  NOT NULL DEFAULT '',
  `arguments`        TEXT         NULL COMMENT '工具参数(JSON)',
  `result_summary`   VARCHAR(1000) NOT NULL DEFAULT '',
  `status`           TINYINT      NOT NULL DEFAULT 1 COMMENT '1成功 0失败/拒绝',
  `ip`               VARCHAR(64)  NOT NULL DEFAULT '',
  `is_ai_initiated`  TINYINT      NOT NULL DEFAULT 1 COMMENT '是否AI发起',
  `model`            VARCHAR(64)  NOT NULL DEFAULT '' COMMENT '对话使用的模型名',
  `create_time`      DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `idx_user` (`user_id`),
  KEY `idx_tool` (`tool_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI动作审计';

-- ---------------------------------------------------------
-- AI 工具开关配置 (管理员可动态启用/停用；工具定义以代码为准，不落库)
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `sys_ai_tool`;
CREATE TABLE `sys_ai_tool` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `tool_name`   VARCHAR(64)  NOT NULL COMMENT '工具名(对应 AiTool.name())',
  `enabled`     TINYINT      NOT NULL DEFAULT 1 COMMENT '是否对AI可用 1启用 0禁用',
  `sort`        INT          NOT NULL DEFAULT 0 COMMENT '显示顺序',
  `remark`      VARCHAR(255) NOT NULL DEFAULT '' COMMENT '备注',
  `create_time` DATETIME     NULL DEFAULT NULL,
  `update_time` DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_tool_name` (`tool_name`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='AI工具开关配置';

-- ---------------------------------------------------------
-- 业务示例：公告（演示「新增业务模块 → 列表页 → AI 工具按权限接入」完整链路）
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `demo_notice`;
CREATE TABLE `demo_notice` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `title`       VARCHAR(200) NOT NULL DEFAULT '' COMMENT '标题',
  `content`     TEXT         NULL COMMENT '内容',
  `type`        TINYINT      NOT NULL DEFAULT 1 COMMENT '类型 1通知 2公告',
  `status`      TINYINT      NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1已发布',
  `create_time` DATETIME     NULL DEFAULT NULL,
  `update_time` DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业务示例-公告';

-- ---------------------------------------------------------
-- 业务示例：客户（演示「新增业务模块 → 文件导入 → AI 工具按权限接入」完整链路）
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `demo_customer`;
CREATE TABLE `demo_customer` (
  `id`             BIGINT       NOT NULL AUTO_INCREMENT,
  `name`           VARCHAR(200) NOT NULL DEFAULT '' COMMENT '客户名称',
  `contact_person`  VARCHAR(100) NULL COMMENT '联系人',
  `phone`          VARCHAR(50)  NULL COMMENT '联系电话',
  `email`          VARCHAR(200) NULL COMMENT '邮箱',
  `company`        VARCHAR(200) NULL COMMENT '公司名称',
  `address`        VARCHAR(500) NULL COMMENT '地址',
  `level`          TINYINT      NOT NULL DEFAULT 1 COMMENT '等级 1普通 2VIP 3战略',
  `status`         TINYINT      NOT NULL DEFAULT 0 COMMENT '状态 0潜在 1活跃 2流失',
  `remark`         VARCHAR(500) NULL COMMENT '备注',
  `create_time`    DATETIME     NULL DEFAULT NULL,
  `update_time`    DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业务示例-客户';

-- ---------------------------------------------------------
-- 业务示例：客户附件
-- ---------------------------------------------------------
DROP TABLE IF EXISTS `demo_customer_attachment`;
CREATE TABLE `demo_customer_attachment` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `customer_id`  BIGINT       NOT NULL COMMENT '关联客户ID',
  `file_name`    VARCHAR(255) NOT NULL DEFAULT '' COMMENT '原始文件名',
  `file_path`    VARCHAR(500) NOT NULL DEFAULT '' COMMENT '存储路径',
  `file_size`    BIGINT       NOT NULL DEFAULT 0 COMMENT '文件大小(字节)',
  `mime_type`    VARCHAR(200) NULL COMMENT 'MIME类型',
  `create_time`  DATETIME     NULL DEFAULT NULL,
  `update_time`  DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`),
  INDEX `idx_customer_id` (`customer_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业务示例-客户附件';

SET FOREIGN_KEY_CHECKS = 1;
