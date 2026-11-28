package com.zhq.taskforge.common.constants;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * 权限常量类
 * 统一管理系统权限字符串
 */
public class PermissionConstants {

    /**
     * 用户模块权限
     */
    public static final String USER_LIST = "system:user:list";
    public static final String USER_QUERY = "system:user:query";
    public static final String USER_ADD = "system:user:add";
    public static final String USER_EDIT = "system:user:edit";
    public static final String USER_REMOVE = "system:user:remove";
    public static final String USER_RESET_PWD = "system:user:resetPwd";
    /** 用户导入导出（菜单 1004 / 1005） */
    public static final String USER_EXPORT = "system:user:export";
    public static final String USER_IMPORT = "system:user:import";

    /**
     * 角色模块权限
     */
    public static final String ROLE_LIST = "system:role:list";
    public static final String ROLE_QUERY = "system:role:query";
    public static final String ROLE_ADD = "system:role:add";
    public static final String ROLE_EDIT = "system:role:edit";
    public static final String ROLE_REMOVE = "system:role:remove";
    /** 角色分配用户（复用角色编辑） */
    public static final String ROLE_AUTH_USER = "system:role:edit";

    /**
     * 菜单模块权限
     */
    public static final String MENU_LIST = "system:menu:list";
    public static final String MENU_QUERY = "system:menu:query";
    public static final String MENU_ADD = "system:menu:add";
    public static final String MENU_EDIT = "system:menu:edit";
    public static final String MENU_REMOVE = "system:menu:remove";

    /**
     * 部门模块权限
     */
    public static final String DEPT_LIST = "system:dept:list";
    public static final String DEPT_QUERY = "system:dept:query";
    public static final String DEPT_ADD = "system:dept:add";
    public static final String DEPT_EDIT = "system:dept:edit";
    public static final String DEPT_REMOVE = "system:dept:remove";

    /**
     * 岗位模块权限
     */
    public static final String POST_LIST = "system:post:list";
    public static final String POST_QUERY = "system:post:query";
    public static final String POST_ADD = "system:post:add";
    public static final String POST_EDIT = "system:post:edit";
    public static final String POST_REMOVE = "system:post:remove";

    /**
     * 字典模块权限
     */
    public static final String DICT_LIST = "system:dict:list";
    public static final String DICT_QUERY = "system:dict:query";
    public static final String DICT_ADD = "system:dict:add";
    public static final String DICT_EDIT = "system:dict:edit";
    public static final String DICT_REMOVE = "system:dict:remove";

    /**
     * 参数设置模块权限
     */
    public static final String CONFIG_LIST = "system:config:list";
    public static final String CONFIG_QUERY = "system:config:query";
    public static final String CONFIG_ADD = "system:config:add";
    public static final String CONFIG_EDIT = "system:config:edit";
    public static final String CONFIG_REMOVE = "system:config:remove";

    /**
     * 操作日志权限
     */
    public static final String OPERLOG_LIST = "monitor:operlog:list";
    public static final String OPERLOG_QUERY = "monitor:operlog:query";
    public static final String OPERLOG_REMOVE = "monitor:operlog:remove";

    /**
     * 登录日志权限
     */
    public static final String LOGININFOR_LIST = "monitor:logininfor:list";
    public static final String LOGININFOR_QUERY = "monitor:logininfor:query";
    public static final String LOGININFOR_REMOVE = "monitor:logininfor:remove";

    /**
     * 公共模块
     */
    public static final String NOTICE_LIST = "system:notice:list";
    public static final String NOTICE_QUERY = "system:notice:query";
    public static final String NOTICE_ADD = "system:notice:add";
    public static final String NOTICE_EDIT = "system:notice:edit";
    public static final String NOTICE_REMOVE = "system:notice:remove";

    /**
     * 项目模块
     */
    public static final String PROJECT_LIST = "project:manage:list";
    public static final String PROJECT_QUERY = "project:manage:query";
    public static final String PROJECT_DETAIL = "project:manage:detail";
    public static final String PROJECT_ADD = "project:manage:add";
    public static final String PROJECT_EDIT = "project:manage:edit";
    /** 与菜单 perms 对齐：project:manage:delete */
    public static final String PROJECT_REMOVE = "project:manage:delete";
    public static final String PROJECT_ARCHIVE = "project:manage:archive";
    public static final String PROJECT_CANCEL_ARCHIVE = "project:manage:cancelArchive";
    public static final String PROJECT_QUIT = "project:manage:quit";
    public static final String PROJECT_COLLECT = "project:manage:collect";
    public static final String PROJECT_CANCEL_COLLECT = "project:manage:cancelCollect";
    /** I4：首页统计 / 进行中 / 下拉（对齐 sys_menu） */
    public static final String PROJECT_STATISTICS = "project:manage:statistics";
    public static final String PROJECT_DOING = "project:manage:doing";
    public static final String PROJECT_SELECT = "project:manage:select";

    /**
     * 任务模块（对齐 sys_menu perms）
     */
    public static final String PROJECT_TASK_ADD = "project:task:add";
    public static final String PROJECT_TASK_DETAIL = "project:task:detail";
    public static final String PROJECT_TASK_LIST = "project:task:list";
    public static final String PROJECT_TASK_EDIT = "project:task:edit";
    public static final String PROJECT_TASK_DELETE = "project:task:delete";
    public static final String PROJECT_TASK_ADD_CHILD = "project:task:addChildTask";
    public static final String PROJECT_TASK_ADD_COMMENT = "project:task:addComment";
    public static final String PROJECT_TASK_LOG_LIST = "project:task:logList";
    public static final String PROJECT_TASK_IMPORT = "project:task:import";
    /** I3：我的任务 / 概况 / 燃尽（对齐 sys_menu；burnDown 菜单可后补） */
    public static final String PROJECT_TASK_MY_LIST = "project:task:queryMyTaskList";
    public static final String PROJECT_TASK_SITUATION = "project:task:situation";
    public static final String PROJECT_TASK_BURNDOWN = "project:task:burnDownChart";

    /**
     * 项目阶段（对齐 sys_menu perms；设为当前阶段复用 PROJECT_EDIT）
     */
    public static final String PROJECT_STAGE_LIST = "project:stage:list";
    public static final String PROJECT_STAGE_ADD = "project:stage:add";
    public static final String PROJECT_STAGE_EDIT = "project:stage:edit";
    public static final String PROJECT_STAGE_DELETE = "project:stage:delete";

    /**
     * 项目文件（对齐 sys_menu perms）
     */
    public static final String PROJECT_FILE_UPLOAD = "project:file:upload";
    public static final String PROJECT_FILE_LIST = "project:file:queryFileList";
    public static final String PROJECT_FILE_RENAME = "project:file:rename";
    public static final String PROJECT_FILE_DELETE = "project:file:delete";

    /** 项目动态 */
    public static final String PROJECT_LOG_LIST = "project:log:list";

    /** 任务类型 */
    public static final String PROJECT_TASK_TYPE_LIST = "project:taskType:list";
    public static final String PROJECT_TASK_TYPE_ADD = "project:taskType:add";
    public static final String PROJECT_TASK_TYPE_EDIT = "project:taskType:edit";
    public static final String PROJECT_TASK_TYPE_REMOVE = "project:taskType:remove";

    /** 任务认领（非流程 claim） */
    public static final String PROJECT_TASK_CLAIM = "project:task:claim";

    /**
     * 工作流权限常量
     */
    public static final String WORKFLOW_PROCESS_LIST = "workflow:process:list";
    public static final String WORKFLOW_PROCESS_DEPLOY = "workflow:process:deploy";
    public static final String WORKFLOW_PROCESS_START = "workflow:process:start";
    public static final String WORKFLOW_TASK_COMPLETE = "workflow:task:complete";
    public static final String WORKFLOW_TASK_REJECT = "workflow:task:reject";
    public static final String PROJECT_TASK_APPROVE = "project:task:approve";
    public static final String PROJECT_APPROVE = "project:manage:approve";

    /**
     * 项目成员（对齐 sys_menu / pmhub perms）
     */
    public static final String PROJECT_MEMBER_LIST = "project:member:list";
    public static final String PROJECT_MEMBER_ADD = "project:member:inviteMemberList";
    public static final String PROJECT_MEMBER_REMOVE = "project:member:removeMemberList";

    /**
     * 定时任务权限常量
     */
    public static final String MONITOR_JOB_LIST = "monitor:job:list";
    public static final String MONITOR_JOB_QUERY = "monitor:job:query";
    public static final String MONITOR_JOB_ADD = "monitor:job:add";
    public static final String MONITOR_JOB_EDIT = "monitor:job:edit";
    public static final String MONITOR_JOB_REMOVE = "monitor:job:remove";
    /** 启停 / 立即执行 */
    public static final String MONITOR_JOB_CHANGE_STATUS = "monitor:job:changeStatus";
    /** @deprecated 使用 MONITOR_JOB_CHANGE_STATUS */
    public static final String MONITOR_JOB_RUN = MONITOR_JOB_CHANGE_STATUS;

    /**
     * 在线用户
     */
    public static final String ONLINE_LIST = "monitor:online:list";
    public static final String ONLINE_FORCE_LOGOUT = "monitor:online:forceLogout";

    /**
     * 服务与缓存监控权限常量
     */
    public static final String MONITOR_SERVER_LIST = "monitor:server:list";
    public static final String MONITOR_CACHE_LIST = "monitor:cache:list";
    public static final String MONITOR_CACHE_REMOVE = "monitor:cache:remove";

    /**
     * 代码生成权限常量
     */
    public static final String GEN_LIST = "tool:gen:list";
    public static final String GEN_QUERY = "tool:gen:query";
    public static final String GEN_EDIT = "tool:gen:edit";
    public static final String GEN_REMOVE = "tool:gen:remove";
    public static final String GEN_IMPORT = "tool:gen:import";
    public static final String GEN_PREVIEW = "tool:gen:preview";
    public static final String GEN_CODE = "tool:gen:code";

     /**
     * 流程平台权限常量
     */
     public static final String WF_CATEGORY_LIST = "workflow:category:list";
     public static final String WF_CATEGORY_QUERY = "workflow:category:query";
     public static final String WF_CATEGORY_ADD = "workflow:category:add";
     public static final String WF_CATEGORY_EDIT = "workflow:category:edit";
     public static final String WF_CATEGORY_REMOVE = "workflow:category:remove";
     public static final String WF_CATEGORY_LIST_ALL = "workflow:category:listAll";
 
     public static final String WF_FORM_LIST = "workflow:form:list";
     public static final String WF_FORM_QUERY = "workflow:form:query";
     public static final String WF_FORM_ADD = "workflow:form:add";
     public static final String WF_FORM_EDIT = "workflow:form:edit";
     public static final String WF_FORM_REMOVE = "workflow:form:remove";
 
     public static final String WF_MODEL_LIST = "workflow:model:list";
     public static final String WF_MODEL_QUERY = "workflow:model:query";
     public static final String WF_MODEL_SAVE = "workflow:model:save";
     public static final String WF_MODEL_REMOVE = "workflow:model:remove";
     public static final String WF_MODEL_EXPORT = "workflow:model:export";
     public static final String WF_MODEL_IMPORT = "workflow:model:import";
     public static final String WF_MODEL_DEPLOY = "workflow:model:deploy";
 
     public static final String WF_DEPLOY_LIST = "workflow:deploy:list";
     public static final String WF_DEPLOY_QUERY = "workflow:deploy:query";
     public static final String WF_DEPLOY_REMOVE = "workflow:deploy:remove";
     public static final String WF_DEPLOY_STATE = "workflow:deploy:state";
 
     public static final String WF_PROCESS_OWN_LIST = "workflow:process:ownList";
     public static final String WF_PROCESS_QUERY = "workflow:process:query";
     public static final String WF_PROCESS_CANCEL = "workflow:process:cancel";
     public static final String WF_PROCESS_CLAIM = "workflow:process:claim";
     public static final String WF_PROCESS_CLAIM_LIST = "workflow:process:claimList";
     /** 转办 / 委派 / 抄送都算「办理」 */
     public static final String WF_PROCESS_APPROVAL = "workflow:process:approval";
     public static final String WF_PROCESS_COPY_LIST = "workflow:process:copyList";

    /** 物料管理权限常量 */
    public static final String MATERIALS_LIST = "materials:materials:list";
    public static final String MATERIALS_ADD = "materials:materials:add";
    public static final String MATERIALS_EDIT = "materials:materials:edit";
    public static final String MATERIALS_REMOVE = "materials:materials:remove";
    public static final String MATERIALS_EXPORT = "materials:materials:export";
    public static final String MATERIALS_IMPORT = "materials:materials:import";
    public static final String MATERIALS_APPROVAL_SET = "materials:approvalSet:edit";
    public static final String MATERIALS_SCRAP_START = "materials:scrap:start";

    /** 文档类型与文档记录权限常量 */
    public static final String DOCUMENT_TYPE_LIST = "document:type:list";
    public static final String DOCUMENT_TYPE_ADD = "document:type:add";
    public static final String DOCUMENT_TYPE_EDIT = "document:type:edit";
    public static final String DOCUMENT_TYPE_REMOVE = "document:type:remove";
    public static final String DOCUMENT_DATA_LIST = "document:data:list";
    public static final String DOCUMENT_DATA_ADD = "document:data:add";
    public static final String DOCUMENT_DATA_EDIT = "document:data:edit";
    public static final String DOCUMENT_DATA_REMOVE = "document:data:remove";

    /** 公共网盘与分享权限常量 */
    public static final String PUBLIC_FILE_LIST = "public:file:list";
    public static final String PUBLIC_FILE_UPLOAD = "public:file:upload";
    public static final String PUBLIC_FILE_MKDIR = "public:file:mkdir";
    public static final String PUBLIC_FILE_RENAME = "public:file:rename";
    public static final String PUBLIC_FILE_REMOVE = "public:file:remove";
    public static final String PUBLIC_FILE_DOWNLOAD = "public:file:download";
    public static final String PUBLIC_LINK_LIST = "public:link:list";
    public static final String PUBLIC_LINK_CREATE = "public:link:create";
    public static final String PUBLIC_LINK_DISABLE = "public:link:disable";

    /** 站内消息权限常量 */
    public static final String OA_MESSAGE_LIST = "oa:message:list";
    public static final String OA_MESSAGE_READ = "oa:message:read";

    /** 异步消息 Outbox 运维权限常量 */
    public static final String TOOL_ASYNC_LIST = "tool:async:list";
    public static final String TOOL_ASYNC_RETRY = "tool:async:retry";

    private static volatile Set<String> ALL_PERMISSIONS;

    /**
     * 收集本类中所有 public static final String 权限常量，供超级管理员兜底授权使用，
     * 避免菜单表尚未补齐个别按钮 perms 时导致 hasAnyAuthority 误拦 admin。
     */
    public static Set<String> allPermissions() {
        if (ALL_PERMISSIONS == null) {
            Set<String> perms = new HashSet<>();
            for (Field field : PermissionConstants.class.getDeclaredFields()) {
                int mod = field.getModifiers();
                if (Modifier.isPublic(mod) && Modifier.isStatic(mod) && Modifier.isFinal(mod)
                        && field.getType() == String.class) {
                    try {
                        Object val = field.get(null);
                        if (val instanceof String s && !s.isBlank()) {
                            perms.add(s.trim());
                        }
                    } catch (IllegalAccessException ignored) {
                    }
                }
            }
            ALL_PERMISSIONS = Collections.unmodifiableSet(perms);
        }
        return ALL_PERMISSIONS;
    }

}
