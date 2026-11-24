-- Sprint R / F12：补齐物料权限字（admin userId=1 走 selectPermsAll，改完需重新登录）
UPDATE sys_menu SET perms = 'materials:materials:remove' WHERE menu_id = 2082 AND perms = 'materials:materials:delete';

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2180, '导入', 2024, 6, '', NULL, 1, 0, 'F', '0', '0', 'materials:materials:import', '#', 'admin', NOW(), '', NULL, '物料导入'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'materials:materials:import');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2181, '审批配置', 2145, 1, '', NULL, 1, 0, 'F', '0', '0', 'materials:approvalSet:edit', '#', 'admin', NOW(), '', NULL, '物料报废审批配置'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'materials:approvalSet:edit');

INSERT INTO sys_menu (menu_id, menu_name, parent_id, order_num, path, component, is_frame, is_cache, menu_type, visible, status, perms, icon, create_by, create_time, update_by, update_time, remark)
SELECT 2182, '发起报废', 2145, 2, '', NULL, 1, 0, 'F', '0', '0', 'materials:scrap:start', '#', 'admin', NOW(), '', NULL, '发起物料报废审批'
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE perms = 'materials:scrap:start');
