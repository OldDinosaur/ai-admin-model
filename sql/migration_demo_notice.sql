-- ============================================================
--  增量迁移：业务示例-公告模块（demo_notice 表 + 菜单 5/500/5001-5005 + 角色授权 + i18n + 种子）
--  适用于「已 seed 的运行库」，幂等：可重复执行，不丢已有数据。
--  首次全新部署直接跑 schema.sql + data.sql 即可，无需本文件。
--  执行：
--    mysql -h127.0.0.1 -P3306 -uroot -p --default-character-set=utf8mb4 sys_template < migration_demo_notice.sql
-- ============================================================

USE `sys_template`;
SET NAMES utf8mb4;

-- 1) 公告表
CREATE TABLE IF NOT EXISTS `demo_notice` (
  `id`          BIGINT       NOT NULL AUTO_INCREMENT,
  `title`       VARCHAR(200) NOT NULL DEFAULT '' COMMENT '标题',
  `content`     TEXT         NULL COMMENT '内容',
  `type`        TINYINT      NOT NULL DEFAULT 1 COMMENT '类型 1通知 2公告',
  `status`      TINYINT      NOT NULL DEFAULT 0 COMMENT '状态 0草稿 1已发布',
  `create_time` DATETIME     NULL DEFAULT NULL,
  `update_time` DATETIME     NULL DEFAULT NULL,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='业务示例-公告';

-- 2) 菜单目录 + 菜单 + 按钮权限点
INSERT INTO `sys_menu`
  (`id`,`parent_id`,`name`,`type`,`path`,`component`,`perms`,`icon`,`sort`,`visible`,`keep_alive`,`i18n_key`,`create_time`) VALUES
  (5,0,'业务示例','M','/demo','','','Files',5,1,1,'menu.demo',NOW()),
  (500,5,'公告管理','C','notice','demo/notice/index','demo:notice:list','Bell',1,1,1,'menu.notice',NOW()),
  (5001,500,'公告查询','F','','','demo:notice:query','',1,1,1,'',NOW()),
  (5002,500,'公告新增','F','','','demo:notice:add','',2,1,1,'',NOW()),
  (5003,500,'公告修改','F','','','demo:notice:edit','',3,1,1,'',NOW()),
  (5004,500,'公告删除','F','','','demo:notice:remove','',4,1,1,'',NOW()),
  (5005,500,'公告导出','F','','','demo:notice:export','',5,1,1,'',NOW())
ON DUPLICATE KEY UPDATE
  `parent_id`=VALUES(`parent_id`),`name`=VALUES(`name`),`type`=VALUES(`type`),
  `path`=VALUES(`path`),`component`=VALUES(`component`),`perms`=VALUES(`perms`),
  `icon`=VALUES(`icon`),`sort`=VALUES(`sort`),`visible`=VALUES(`visible`),
  `keep_alive`=VALUES(`keep_alive`),`i18n_key`=VALUES(`i18n_key`);

-- 3) 角色授权：普通角色(2)仅授「查看/查询」，演示同一模块内 AI 工具按权限分级（写/导出工具其无权调用）
INSERT IGNORE INTO `sys_role_menu` (`role_id`,`menu_id`) VALUES
  (2,5),(2,500),(2,5001);

-- 4) 菜单标题国际化
INSERT INTO `sys_i18n` (`lang`,`msg_key`,`msg_value`,`module`) VALUES
  ('zh-CN','menu.demo','业务示例','menu'),
  ('zh-CN','menu.notice','公告管理','menu'),
  ('en-US','menu.demo','Demo','menu'),
  ('en-US','menu.notice','Notices','menu')
ON DUPLICATE KEY UPDATE `msg_value`=VALUES(`msg_value`),`module`=VALUES(`module`);

-- 5) 种子公告（仅在不存在时插入，不覆盖已被编辑的同 id 记录）
INSERT IGNORE INTO `demo_notice` (`id`,`title`,`content`,`type`,`status`,`create_time`,`update_time`) VALUES
  (1,'系统上线通知','后台管理系统模板已上线，欢迎体验。',1,1,NOW(),NOW()),
  (2,'关于账号安全的公告','请妥善保管账号密码，勿泄露给他人。',2,1,NOW(),NOW()),
  (3,'（草稿）下周维护计划','计划于下周对系统进行例行维护，具体时间待定。',1,0,NOW(),NOW());

-- 说明：本模块新增的 5 个 AI 工具（notice_search/create/update/delete/export）
-- 由后端 AiToolSyncRunner 在下次启动时自动写入 sys_ai_tool：读工具(search/export)默认启用，
-- 写工具(create/update/delete)默认禁用，需管理员在「AI 助手 / 工具管理」页显式开启。无需在此插入。