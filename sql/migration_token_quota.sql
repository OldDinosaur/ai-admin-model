-- ============================================================
--  增量迁移：用户 Token 配额管理
--  给 sys_user 表添加 token_quota（配额）和 token_used（已用）字段
--  适用于「已 seed 的运行库」，幂等：可重复执行。
--  执行：
--    mysql -h127.0.0.1 -P3306 -uroot -p --default-character-set=utf8mb4 sys_template < migration_token_quota.sql
-- ============================================================

USE `sys_template`;
SET NAMES utf8mb4;

-- 1) 给 sys_user 添加 Token 配额字段（quota=0 表示不限制）
--    使用存储过程实现幂等（MySQL 8 不支持 ALTER TABLE ... ADD COLUMN IF NOT EXISTS）
DROP PROCEDURE IF EXISTS `migration_add_token_columns`;
DELIMITER //
CREATE PROCEDURE `migration_add_token_columns`()
BEGIN
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'token_quota') THEN
        ALTER TABLE `sys_user` ADD COLUMN `token_quota` BIGINT NOT NULL DEFAULT 0 COMMENT 'AI对话Token配额(0=不限)' AFTER `remark`;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM INFORMATION_SCHEMA.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'sys_user' AND COLUMN_NAME = 'token_used') THEN
        ALTER TABLE `sys_user` ADD COLUMN `token_used` BIGINT NOT NULL DEFAULT 0 COMMENT 'AI对话已用Token' AFTER `token_quota`;
    END IF;
END//
DELIMITER ;
CALL `migration_add_token_columns`();
DROP PROCEDURE IF EXISTS `migration_add_token_columns`;
