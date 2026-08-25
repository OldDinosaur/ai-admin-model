-- =========================================================
-- 迁移：移除「AI 自定义 HTTP 工具（工具模型）」特性
--   背景：外部 HTTP 自定义工具引入 SSRF/凭证外泄面，且非必要——
--         AI 对系统自身模块的操作已由「内置工具（代码为源）+ 服务端按登录用户鉴权」覆盖。
--   本脚本把已执行过 migration_ai_tooldef.sql 的运行库回滚到干净状态。
--   幂等：可重复执行。
--
--   执行（Git Bash / PowerShell 均可，按实际连接参数调整）：
--     mysql -h127.0.0.1 -P3306 -uroot -p --default-character-set=utf8mb4 sys_template < migration_remove_ai_tooldef.sql
-- =========================================================

-- 1) 删除可执行工具定义表
DROP TABLE IF EXISTS `sys_ai_tool_def`;

-- 2) 删除菜单与按钮权限（工具模型 菜单 303 + 按钮 3031~3034）
--    先清角色-菜单关联（避免残留脏关联），再删菜单本身
DELETE FROM `sys_role_menu` WHERE `menu_id` IN (303,3031,3032,3033,3034);
DELETE FROM `sys_menu`      WHERE `id`      IN (303,3031,3032,3033,3034);

-- 3) 删除该菜单的国际化文案
DELETE FROM `sys_i18n` WHERE `msg_key` = 'menu.aiToolDef';
