-- ============================================================
--  增量迁移：AI 工具管理（sys_ai_tool 表 + 菜单 302 + i18n）
--  适用于「已 seed 的运行库」，幂等：可重复执行，不丢已有数据。
--  首次全新部署直接跑 schema.sql + data.sql 即可，无需本文件。
--  执行：
--    mysql -h127.0.0.1 -P3306 -uroot -p --default-character-set=utf8mb4 sys_template < migration_ai_tool.sql
-- ============================================================

USE `sys_template`;
SET NAMES utf8mb4;

-- 1) AI 工具开关配置表（数据行由 AiToolSyncRunner 启动时自动同步，无需在此插入）
CREATE TABLE IF NOT EXISTS `sys_ai_tool` (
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

-- 2) 「AI 助手 / 工具管理」菜单 + 按钮权限点（挂在 AI 目录 id=3 下）
INSERT INTO `sys_menu`
  (`id`,`parent_id`,`name`,`type`,`path`,`component`,`perms`,`icon`,`sort`,`visible`,`keep_alive`,`i18n_key`,`create_time`) VALUES
  (302,3,'工具管理','C','tool','ai/tool/index','ai:tool:list','SetUp',3,1,1,'menu.aiTool',NOW()),
  (3021,302,'工具查询','F','','','ai:tool:query','',1,1,1,'',NOW()),
  (3022,302,'工具修改','F','','','ai:tool:edit','',2,1,1,'',NOW())
ON DUPLICATE KEY UPDATE
  `parent_id`=VALUES(`parent_id`),`name`=VALUES(`name`),`type`=VALUES(`type`),
  `path`=VALUES(`path`),`component`=VALUES(`component`),`perms`=VALUES(`perms`),
  `icon`=VALUES(`icon`),`sort`=VALUES(`sort`),`visible`=VALUES(`visible`),
  `keep_alive`=VALUES(`keep_alive`),`i18n_key`=VALUES(`i18n_key`);

-- 3) 菜单标题国际化（超管走 *:*:* 通配自动可见，普通角色不授权，无需 sys_role_menu）
INSERT INTO `sys_i18n` (`lang`,`msg_key`,`msg_value`,`module`) VALUES
  ('zh-CN','menu.aiTool','工具管理','menu'),
  ('en-US','menu.aiTool','AI Tools','menu')
ON DUPLICATE KEY UPDATE `msg_value`=VALUES(`msg_value`),`module`=VALUES(`module`);
