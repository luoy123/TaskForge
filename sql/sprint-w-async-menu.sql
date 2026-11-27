-- Sprint W：异步消息 Outbox 运维菜单与权限（挂在「系统工具」menu_id=3 下；如冲突请按库内实际调整）

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 2920, '异步消息', 3, 5, 'async', 'tool/async/index', '', 1, 0, 'C', '0', '0', 'tool:async:list', 'message', 'admin', NOW(), 'Sprint W Outbox 运维'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2920);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 2921, '异步消息查询', 2920, 1, '', NULL, '', 1, 0, 'F', '0', '0', 'tool:async:list', '#', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2921);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 2922, '异步消息重放', 2920, 2, '', NULL, '', 1, 0, 'F', '0', '0', 'tool:async:retry', '#', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2922);

-- 赋权给超级管理员角色（role_id=1）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 2920 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 2920);
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 2921 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 2921);
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 2922 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id = 1 AND menu_id = 2922);
