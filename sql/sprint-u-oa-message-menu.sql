-- Sprint U：站内消息权限（按钮级，可挂在任意父菜单下）
-- menu_id 用较大空闲值，冲突时自行调整

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 2910, '站内消息', 0, 90, 'oa-message', NULL, '', 1, 0, 'M', '1', '0', '', '#', 'admin', NOW(), 'Sprint U'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2910);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 2911, '消息查询', 2910, 1, '', NULL, '', 1, 0, 'F', '0', '0', 'oa:message:list', '#', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2911);

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, query, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, remark)
SELECT 2912, '消息已读', 2910, 2, '', NULL, '', 1, 0, 'F', '0', '0', 'oa:message:read', '#', 'admin', NOW(), ''
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE menu_id = 2912);

-- 给超级管理员角色（role_id=1）
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 2911 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=1 AND menu_id=2911);
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 2912 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=1 AND menu_id=2912);
INSERT INTO sys_role_menu (role_id, menu_id)
SELECT 1, 2910 FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_role_menu WHERE role_id=1 AND menu_id=2910);
