# Sprint Q 完整代码指南（Q1–Q9）

> 配套计划：[17-sprint-q-system-task-gap.md](./17-sprint-q-system-task-gap.md)  
> 用法：按 Q1 → Q9 顺序敲。每一步末尾有「验证」，验证通过再进下一步。  
> 包名：`com.zhq.taskforge.*`；对照只读：`E:\pmhub-boot`。

---

## 先看清楚的几件事（写之前必读）

| 现状 | 影响 | 本指南处理 |
|------|------|------------|
| `UploadTypeEnum` **已经有** `TEMPLATE("template", "uploadTemplateFileExecutor")`，工厂会按枚举注册 | 缺的是 Bean，不是枚举 | 只新建 `UploadTemplateFileExecutor`，**不要再改枚举**（改了会重复） |
| `TaskForgeConfig` 已有 `getTemplatePath()`，**没有** avatar | 头像没目录 | 加 `getAvatarPath()` |
| `SecurityConfig` 已把 `/register` 放进 `permitAll` | 不用再改白名单 | Q3 只加 Controller + Service + 配置键 |
| `pmhub_project_task.task_type_id`、实体 `ProjectTask.taskTypeId` 已有 | 不用改表 | `TaskReqVO` 加字段，`add` 时写入即可 |
| 任务状态 `4` = `ProjectTaskStatusEnum.NO_CLAIMED`（待认领） | 认领入口 | Q9 校验 status==4 |
| 用户导入导出权限菜单已有：`system:user:export` / `import` | 加常量即可 | 不用插菜单 |
| 项目动态权限：`project:log:list`（菜单 2069） | 同上 | |
| pmhub「角色分配用户」在 `SysRoleController` `/system/role/authUser/*` | 计划写在 user 下 | **本指南跟计划**：挂在 `SysUserController` 的 `/system/user/authRole/*`（注释里说明与 pmhub 差异） |
| 计划导入规则：已存在则**更新昵称+手机** | 与 pmhub `updateSupport` 整行更新不同 | 按计划：存在→只改 nickName/phonenumber；不存在→插入+初始密码 |
| `sys.user.initPassword`、`sys.account.registerUser` 可能库里没有 | 读到 null 会 NPE / 无法注册 | 指南里给 SQL，先插入再测 |

改了 `common` / `system` / `framework` / `project` 后：

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run
```

最终文件清单（✚ 新建，✎ 修改）：

```text
taskforge-common
  ✎ constants/PermissionConstants.java
  ✎ config/TaskForgeConfig.java          # getAvatarPath
  ✎ utils/file/FileUploadUtils.java      # uploadAvatarFile（可选）
  ✚ utils/file/FilePathUtils.java        # Q4 路径安全校验（也可内联在 Controller）
  ✚ core/domain/model/RegisterBody.java

taskforge-system
  ✚ domain/vo/UserExcelVO.java
  ✚ domain/bo/AuthRoleBo.java            # roleId + userIds
  ✎ mapper/SysUserMapper.java + resources/mapper/system/SysUserMapper.xml
  ✎ service/ISysUserService.java
  ✎ service/impl/SysUserServiceImpl.java

taskforge-framework
  ✚ web/service/SysRegisterService.java

taskforge-admin/.../controller
  ✎ system/SysUserController.java
  ✎ system/SysProfileController.java
  ✚ system/SysRegisterController.java
  ✚ common/CommonController.java         # Q4
  ✚ project/TaskTypeController.java
  ✚ project/ProjectLogController.java
  ✎ project/ProjectFileController.java   # zip
  ✎ project/ProjectTaskController.java   # claim

taskforge-project
  ✚ domain/TaskType.java
  ✚ mapper/TaskTypeMapper.java
  ✚ service/ITaskTypeService + impl
  ✚ service/IProjectLogService + impl
  ✚ service/file/UploadTemplateFileExecutor.java
  ✎ service/IProjectFileService + impl   # zip
  ✎ service/IProjectTaskService + impl   # claim + add 写 taskTypeId
  ✎ domain/vo/task/TaskReqVO.java        # taskTypeId
```

---

## Q0 权限常量 + 配置 SQL

在 `PermissionConstants` 用户区后补：

```java
    /** 用户导入导出（菜单 1004 / 1005） */
    public static final String USER_EXPORT = "system:user:export";
    public static final String USER_IMPORT = "system:user:import";

    /** 角色分配用户（复用角色编辑权限即可；也可单独拆） */
    public static final String ROLE_AUTH_USER = "system:role:edit";

    /** 项目动态 */
    public static final String PROJECT_LOG_LIST = "project:log:list";

    /** 任务类型（库表有、菜单可后补；先用这些字符串，admin 自带全权限） */
    public static final String PROJECT_TASK_TYPE_LIST = "project:taskType:list";
    public static final String PROJECT_TASK_TYPE_ADD = "project:taskType:add";
    public static final String PROJECT_TASK_TYPE_EDIT = "project:taskType:edit";
    public static final String PROJECT_TASK_TYPE_REMOVE = "project:taskType:remove";

    /** 任务认领（非流程 claim） */
    public static final String PROJECT_TASK_CLAIM = "project:task:claim";
```

在库里执行（没有再插；有则跳过）：

```sql
-- 初始密码（导入新用户用）
INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT '用户管理-账号初始密码', 'sys.user.initPassword', '123456', 'Y', 'admin', NOW(), 'Sprint Q 导入默认密码'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'sys.user.initPassword');

-- 注册开关，默认关闭
INSERT INTO sys_config (config_name, config_key, config_value, config_type, create_by, create_time, remark)
SELECT '账号自助注册', 'sys.account.registerUser', 'false', 'Y', 'admin', NOW(), 'true 才允许 POST /register'
WHERE NOT EXISTS (SELECT 1 FROM sys_config WHERE config_key = 'sys.account.registerUser');
```

> 思考题：为什么注册默认要 `false`？  
> 答：开放注册等于任何人能进系统；生产必须显式打开，并配验证码 / 默认角色。

---

## Q1 用户导入导出 + 角色分配用户

### 1.1 `UserExcelVO`

路径：`taskforge-system/.../domain/vo/UserExcelVO.java`

```java
package com.zhq.taskforge.system.domain.vo;

import com.alibaba.excel.annotation.ExcelProperty;
import lombok.Data;

/**
 * 用户导入 / 导出行。
 * <p>
 * 表头必须和 @ExcelProperty 一致；导入时只认这些列。
 */
@Data
public class UserExcelVO {

    @ExcelProperty("用户名称")
    private String userName;

    @ExcelProperty("用户昵称")
    private String nickName;

    @ExcelProperty("手机号")
    private String phonenumber;

    @ExcelProperty("邮箱")
    private String email;

    /** 0=男 1=女 2=未知，导出时写成数字字符串即可 */
    @ExcelProperty("性别")
    private String sex;

    /** 0=正常 1=停用 */
    @ExcelProperty("状态")
    private String status;
}
```

### 1.2 `AuthRoleBo`

```java
package com.zhq.taskforge.system.domain.bo;

import java.util.List;
import lombok.Data;

/**
 * 给某个角色批量绑用户。
 * <p>
 * 语义（写进接口注释，前后端对齐）：
 * <ul>
 *   <li>增量绑定：userIds 里还没有该角色关系的插入；已有的跳过。</li>
 *   <li>不删除「不在本次列表里」的其它用户。</li>
 * </ul>
 */
@Data
public class AuthRoleBo {
    private Long roleId;
    private List<Long> userIds;
}
```

### 1.3 Mapper：已分配 / 未分配

`SysUserMapper.java` 追加：

```java
    /**
     * 已拥有 roleId 的用户（join sys_user_role）。
     * @param roleId 必填
     * @param userName 可选模糊
     */
    List<SysUser> selectAllocatedList(@Param("roleId") Long roleId,
                                      @Param("userName") String userName);

    /**
     * 尚未拥有 roleId 的用户（not exists）。
     */
    List<SysUser> selectUnallocatedList(@Param("roleId") Long roleId,
                                        @Param("userName") String userName);
```

`taskforge-system/src/main/resources/mapper/system/SysUserMapper.xml`（没有就新建，并确认 `application.yml` 扫得到）：

```xml
<?xml version="1.0" encoding="UTF-8" ?>
<!DOCTYPE mapper PUBLIC "-//mybatis.org//DTD Mapper 3.0//EN"
        "http://mybatis.org/dtd/mybatis-3-mapper.dtd">
<mapper namespace="com.zhq.taskforge.system.mapper.SysUserMapper">

    <!-- 已分配：u 在 sys_user_role 里有这条 roleId -->
    <select id="selectAllocatedList" resultType="com.zhq.taskforge.common.core.domain.entity.SysUser">
        SELECT u.user_id, u.dept_id, u.user_name, u.nick_name, u.email, u.phonenumber, u.status, u.create_time
        FROM sys_user u
        INNER JOIN sys_user_role ur ON u.user_id = ur.user_id
        WHERE u.del_flag = 0
          AND ur.role_id = #{roleId}
        <if test="userName != null and userName != ''">
            AND u.user_name LIKE CONCAT('%', #{userName}, '%')
        </if>
        ORDER BY u.user_id
    </select>

    <!-- 未分配：不存在 (user_id, roleId) 这条关系 -->
    <select id="selectUnallocatedList" resultType="com.zhq.taskforge.common.core.domain.entity.SysUser">
        SELECT u.user_id, u.dept_id, u.user_name, u.nick_name, u.email, u.phonenumber, u.status, u.create_time
        FROM sys_user u
        WHERE u.del_flag = 0
          AND NOT EXISTS (
              SELECT 1 FROM sys_user_role ur
              WHERE ur.user_id = u.user_id AND ur.role_id = #{roleId}
          )
        <if test="userName != null and userName != ''">
            AND u.user_name LIKE CONCAT('%', #{userName}, '%')
        </if>
        ORDER BY u.user_id
    </select>
</mapper>
```

> 注意：TaskForge 的 `del_flag` 是整型 `0`，不是 pmhub 字符串 `'0'`。

### 1.4 Service 接口追加

```java
    /** 导出用：按列表相同条件查全量（不分页） */
    List<SysUser> selectUserList(SysUser query);

    /** 导入：见实现类注释 */
    String importUser(List<UserExcelVO> rows, String operName);

    List<SysUser> selectAllocatedList(Long roleId, String userName);

    List<SysUser> selectUnallocatedList(Long roleId, String userName);

    /**
     * 给角色增量绑定用户。
     * 已存在关系跳过；不删其它用户。
     */
    void insertAuthUsers(Long roleId, List<Long> userIds);

    /** 更新头像字段（按 userId） */
    void updateUserAvatar(Long userId, String avatar);

    /** 自助注册插入（不校验超管、默认普通角色） */
    void registerUser(SysUser user);
```

### 1.5 `SysUserServiceImpl` 关键实现（带注释）

```java
    @Override
    public List<SysUser> selectUserList(SysUser sysUser) {
        // 和 selectUserPage 同一套条件，只是不分页，给导出用
        LambdaQueryWrapper<SysUser> qw = new LambdaQueryWrapper<>();
        if (sysUser != null) {
            if (StringUtils.isNotEmpty(sysUser.getUserName())) {
                qw.like(SysUser::getUserName, sysUser.getUserName());
            }
            if (sysUser.getStatus() != null) {
                qw.eq(SysUser::getStatus, sysUser.getStatus());
            }
            if (sysUser.getDeptId() != null) {
                qw.eq(SysUser::getDeptId, sysUser.getDeptId());
            }
        }
        qw.orderByDesc(SysUser::getCreateTime);
        List<SysUser> list = sysUserMapper.selectList(qw);
        list.forEach(u -> u.setPassword(null));
        return list;
    }

    /**
     * 导入规则（对齐计划，写进类注释 / 接口文档）：
     * <ol>
     *   <li>用户名不存在 → 插入；密码 = sys.user.initPassword（BCrypt）</li>
     *   <li>用户名已存在 → 只更新 nickName、phonenumber（不改密码、角色）</li>
     *   <li>单行失败计入失败数，最后拼成一段中文消息返回</li>
     * </ol>
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public String importUser(List<UserExcelVO> rows, String operName) {
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("导入用户数据不能为空");
        }
        // 读初始密码；没有配置就直接失败，逼你先插 SQL
        String initPwd = sysConfigServiceImpl.selectSysConfigByKey("sys.user.initPassword");
        if (!StringUtils.isNotEmpty(initPwd)) {
            throw new ServiceException("缺少参数 sys.user.initPassword，请先在参数设置里配置");
        }

        int success = 0;
        int fail = 0;
        StringBuilder msg = new StringBuilder();

        for (UserExcelVO row : rows) {
            try {
                if (!StringUtils.isNotEmpty(row.getUserName())) {
                    throw new ServiceException("用户名称不能为空");
                }
                SysUser exists = getUserByName(row.getUserName());
                if (exists == null) {
                    // —— 新建 ——
                    SysUser user = new SysUser();
                    user.setUserName(row.getUserName());
                    user.setNickName(StringUtils.isNotEmpty(row.getNickName()) ? row.getNickName() : row.getUserName());
                    user.setPhonenumber(row.getPhonenumber());
                    user.setEmail(row.getEmail());
                    user.setSex(row.getSex());
                    // 状态默认正常
                    user.setStatus(StringUtils.isNotEmpty(row.getStatus())
                            ? Integer.valueOf(row.getStatus()) : 0);
                    user.setPassword(initPwd); // insertUser 里会 encrypt
                    user.setCreateBy(operName);
                    insertUser(user);
                    success++;
                    msg.append("<br/>").append(success).append("、账号 ")
                            .append(row.getUserName()).append(" 导入成功");
                } else {
                    // —— 已存在：只改昵称和手机 ——
                    SysUser patch = new SysUser();
                    patch.setUserId(exists.getUserId());
                    if (StringUtils.isNotEmpty(row.getNickName())) {
                        patch.setNickName(row.getNickName());
                    }
                    if (StringUtils.isNotEmpty(row.getPhonenumber())) {
                        patch.setPhonenumber(row.getPhonenumber());
                    }
                    patch.setUpdateBy(operName);
                    patch.setUpdateTime(LocalDateTime.now());
                    sysUserMapper.updateById(patch);
                    success++;
                    msg.append("<br/>").append(success).append("、账号 ")
                            .append(row.getUserName()).append(" 已更新昵称/手机");
                }
            } catch (Exception e) {
                fail++;
                msg.append("<br/>失败 ").append(fail).append("、账号 ")
                        .append(row.getUserName()).append("：").append(e.getMessage());
            }
        }
        if (fail > 0) {
            throw new ServiceException("导入完成但有失败：成功 " + success + "，失败 " + fail + msg);
        }
        return "全部成功，共 " + success + " 条" + msg;
    }

    @Override
    public List<SysUser> selectAllocatedList(Long roleId, String userName) {
        if (roleId == null) {
            throw new ServiceException("roleId 不能为空");
        }
        List<SysUser> list = sysUserMapper.selectAllocatedList(roleId, userName);
        list.forEach(u -> u.setPassword(null));
        return list;
    }

    @Override
    public List<SysUser> selectUnallocatedList(Long roleId, String userName) {
        if (roleId == null) {
            throw new ServiceException("roleId 不能为空");
        }
        List<SysUser> list = sysUserMapper.selectUnallocatedList(roleId, userName);
        list.forEach(u -> u.setPassword(null));
        return list;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void insertAuthUsers(Long roleId, List<Long> userIds) {
        if (roleId == null) {
            throw new ServiceException("roleId 不能为空");
        }
        if (userIds == null || userIds.isEmpty()) {
            throw new ServiceException("请选择用户");
        }
        // 不能给超管角色乱绑？可选；这里只禁操作 userId=1 当「被操作对象」时的风险在业务外
        for (Long userId : userIds) {
            Long cnt = sysUserRoleMapper.selectCount(new LambdaQueryWrapper<SysUserRole>()
                    .eq(SysUserRole::getRoleId, roleId)
                    .eq(SysUserRole::getUserId, userId));
            if (cnt != null && cnt > 0) {
                continue; // 已有关系，跳过
            }
            SysUserRole ur = new SysUserRole();
            ur.setRoleId(roleId);
            ur.setUserId(userId);
            sysUserRoleMapper.insert(ur);
        }
    }

    @Override
    public void updateUserAvatar(Long userId, String avatar) {
        SysUser u = new SysUser();
        u.setUserId(userId);
        u.setAvatar(avatar);
        u.setUpdateTime(LocalDateTime.now());
        sysUserMapper.updateById(u);
    }

    /**
     * 注册专用插入：加密密码、默认角色。
     * 默认角色 id = 2（常见「普通角色」）；若你库里没有 2，改常量并在注释写明。
     */
    public static final Long REGISTER_DEFAULT_ROLE_ID = 2L;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void registerUser(SysUser user) {
        user.setPassword(SecurityUtils.encryptPassword(user.getPassword()));
        user.setCreateTime(LocalDateTime.now());
        user.setStatus(0);
        sysUserMapper.insert(user);
        // 绑一个默认角色，否则登录后菜单全空
        SysUserRole ur = new SysUserRole();
        ur.setUserId(user.getUserId());
        ur.setRoleId(REGISTER_DEFAULT_ROLE_ID);
        sysUserRoleMapper.insert(ur);
    }
```

> 注意：你现有的 `insertUser` 会 `encryptPassword`。`importUser` 新建时设的是明文 `initPwd`，走 `insertUser` 正好。`registerUser` 自己 encrypt，**不要再调 insertUser**，否则会双重加密。

### 1.6 Controller 追加到 `SysUserController`

```java
    /**
     * 导出用户 Excel。条件与 /list 相同（userName / status / deptId）。
     */
    @GetMapping("/export")
    @Operation(summary = "导出用户")
    @Log(title = "用户管理", businessType = BusinessType.EXPORT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.USER_EXPORT + "')")
    public void export(SysUser query, HttpServletResponse response) throws Exception {
        List<SysUser> users = iSysUserService.selectUserList(query);
        List<UserExcelVO> rows = users.stream().map(u -> {
            UserExcelVO vo = new UserExcelVO();
            vo.setUserName(u.getUserName());
            vo.setNickName(u.getNickName());
            vo.setPhonenumber(u.getPhonenumber());
            vo.setEmail(u.getEmail());
            vo.setSex(u.getSex());
            vo.setStatus(u.getStatus() == null ? null : String.valueOf(u.getStatus()));
            return vo;
        }).toList();

        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setCharacterEncoding("utf-8");
        String fileName = URLEncoder.encode("用户数据", StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");
        EasyExcel.write(response.getOutputStream(), UserExcelVO.class).sheet("用户").doWrite(rows);
    }

    /**
     * 导入用户。规则见 SysUserServiceImpl#importUser。
     */
    @PostMapping("/import")
    @Operation(summary = "导入用户")
    @Log(title = "用户管理", businessType = BusinessType.IMPORT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.USER_IMPORT + "')")
    public R<String> importData(@RequestParam("file") MultipartFile file) throws Exception {
        if (file == null || file.isEmpty()) {
            return R.fail("请上传 Excel");
        }
        List<UserExcelVO> rows = EasyExcel.read(file.getInputStream())
                .head(UserExcelVO.class).sheet().doReadSync();
        String msg = iSysUserService.importUser(rows, SecurityUtils.getUsername());
        return R.ok(msg);
    }

    /** 已分配该角色的用户。pmhub 在 /system/role/authUser/allocatedList */
    @GetMapping("/authRole/allocatedList")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.ROLE_AUTH_USER + "')")
    public R<List<SysUser>> allocatedList(@RequestParam Long roleId,
                                          @RequestParam(required = false) String userName) {
        return R.ok(iSysUserService.selectAllocatedList(roleId, userName));
    }

    @GetMapping("/authRole/unallocatedList")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.ROLE_AUTH_USER + "')")
    public R<List<SysUser>> unallocatedList(@RequestParam Long roleId,
                                            @RequestParam(required = false) String userName) {
        return R.ok(iSysUserService.selectUnallocatedList(roleId, userName));
    }

    /**
     * 保存绑定。body: { "roleId": 2, "userIds": [100, 101] }
     * 增量插入，已存在跳过。
     */
    @PutMapping("/authRole")
    @Log(title = "角色分配用户", businessType = BusinessType.GRANT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.ROLE_AUTH_USER + "')")
    public R<Void> authRole(@RequestBody AuthRoleBo bo) {
        iSysUserService.insertAuthUsers(bo.getRoleId(), bo.getUserIds());
        return R.ok();
    }
```

若 `BusinessType` 没有 `GRANT`，改成 `UPDATE`。

### Q1 验证

```text
1. GET /system/user/export → 下载 xlsx
2. 改一行昵称，POST /system/user/import → 提示已更新
3. 新用户名一行导入 → 能用 initPassword 登录
4. GET .../authRole/unallocatedList?roleId=2 → 有人
5. PUT /system/user/authRole {"roleId":2,"userIds":[新用户id]} → allocatedList 能看到
```

---

## Q2 头像

### 2.1 `TaskForgeConfig` 追加

```java
    /** 头像目录：{profile}/avatar */
    public static String getAvatarPath() {
        return getProfile() + "/avatar";
    }
```

### 2.2 `FileUploadUtils` 追加（可选，Controller 直接调 upload 也行）

```java
    public static String uploadAvatarFile(MultipartFile file) throws IOException {
        return upload(TaskForgeConfig.getAvatarPath(), file);
    }
```

图片扩展名已在 `DEFAULT_ALLOWED_EXTENSION` 里（jpg/png…）。

### 2.3 `SysProfileController` 追加

```java
    /**
     * 上传头像。字段名 avatarfile（对齐 pmhub）。
     * 返回 data 为新头像路径（绝对路径或你约定的可访问 URL）。
     */
    @PostMapping("/avatar")
    @Operation(summary = "上传头像")
    @Log(title = "个人信息", businessType = BusinessType.UPDATE)
    public R<Map<String, String>> avatar(@RequestParam("avatarfile") MultipartFile file) throws Exception {
        if (file == null || file.isEmpty()) {
            return R.fail("上传文件不能为空");
        }
        String path = FileUploadUtils.uploadAvatarFile(file);
        Long userId = SecurityUtils.getUserId();
        iSysUserService.updateUserAvatar(userId, path);

        // 同步 Redis 里的 LoginUser，避免 getProfile 还显示旧图（若你缓存了 user）
        LoginUser loginUser = SecurityUtils.getLoginUser();
        loginUser.getUser().setAvatar(path);
        tokenService.setLoginUser(loginUser);

        Map<String, String> data = new HashMap<>(2);
        data.put("imgUrl", path);
        return R.ok(data);
    }
```

`getProfile` 已 `selectUserById`，会带出 `avatar`，一般不用改。

### Q2 验证

```text
POST /system/user/profile/avatar  form-data: avatarfile=@x.png
→ GET /system/user/profile 里 avatar 有值
```

---

## Q3 注册

### 3.1 `RegisterBody`

`taskforge-common/.../core/domain/model/RegisterBody.java`

```java
package com.zhq.taskforge.common.core.domain.model;

import lombok.Data;

@Data
public class RegisterBody {
    private String username;
    private String password;
    /** 若以后开验证码再用；本 Sprint 可不校验 */
    private String code;
    private String uuid;
}
```

### 3.2 `SysRegisterService`

`taskforge-framework/.../web/service/SysRegisterService.java`

```java
package com.zhq.taskforge.framework.web.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.zhq.taskforge.common.core.domain.entity.SysUser;
import com.zhq.taskforge.common.core.domain.model.RegisterBody;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.system.service.ISysConfigService;
import com.zhq.taskforge.system.service.ISysUserService;

/**
 * 自助注册。开关：sys.account.registerUser = true
 */
@Component
public class SysRegisterService {

    @Autowired
    private ISysConfigService configService;
    @Autowired
    private ISysUserService userService;

    public void register(RegisterBody body) {
        String enabled = configService.selectSysConfigByKey("sys.account.registerUser");
        if (!"true".equalsIgnoreCase(enabled)) {
            // 计划要求：未开放直接失败
            throw new ServiceException("未开放注册");
        }
        if (body == null || !StringUtils.hasText(body.getUsername())
                || !StringUtils.hasText(body.getPassword())) {
            throw new ServiceException("用户名或密码不能为空");
        }
        String username = body.getUsername().trim();
        String password = body.getPassword();
        if (username.length() < 2 || username.length() > 20) {
            throw new ServiceException("用户名长度必须在 2～20");
        }
        if (password.length() < 5 || password.length() > 20) {
            throw new ServiceException("密码长度必须在 5～20");
        }

        SysUser check = new SysUser();
        check.setUserName(username);
        if (!userService.checkUserNameUnique(check)) {
            throw new ServiceException("注册账号已存在");
        }

        SysUser user = new SysUser();
        user.setUserName(username);
        user.setNickName(username);
        user.setPassword(password); // registerUser 内加密
        user.setCreateBy(username);
        userService.registerUser(user);
    }
}
```

### 3.3 `SysRegisterController`

```java
package com.zhq.taskforge.web.controller.system;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.core.domain.model.RegisterBody;
import com.zhq.taskforge.framework.web.service.SysRegisterService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 匿名注册。Security 已 permitAll /register。
 */
@RestController
@Tag(name = "注册")
public class SysRegisterController {

    @Autowired
    private SysRegisterService registerService;

    @PostMapping("/register")
    @Operation(summary = "自助注册")
    public R<Void> register(@RequestBody RegisterBody body) {
        registerService.register(body);
        return R.ok();
    }
}
```

### Q3 验证

```text
开关 false → POST /register → 未开放注册
UPDATE sys_config 为 true → 注册成功 → 登录（默认角色 2 要存在）
```

---

## Q4 通用下载（按相对路径）

`GET /project/file/download?fileId=` 已按文件 id 下本地盘，**保留**。  
本步只补「相对 profile 的 path」下载，给头像 / 临时文件用。

### `CommonController`

```java
package com.zhq.taskforge.web.controller.common;

import java.io.File;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.config.TaskForgeConfig;
import com.zhq.taskforge.common.exception.ServiceException;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;

/**
 * 通用下载：只允许 profile 目录内的相对路径，拒绝 .. 逃逸。
 */
@RestController
@RequestMapping("/common")
@Tag(name = "通用")
public class CommonController {

    /**
     * @param path 相对 TaskForgeConfig.profile 的路径，如 avatar/2026/11/24/xxx.png
     */
    @GetMapping("/download")
    @Operation(summary = "按相对路径下载（限 profile 内）")
    public void download(@RequestParam String path, HttpServletResponse response) throws Exception {
        if (!StringUtils.hasText(path)) {
            throw new ServiceException("path 不能为空");
        }
        // 拒绝绝对路径和 .. 
        if (path.contains("..") || path.startsWith("/") || path.startsWith("\\")
                || path.contains(":")) {
            throw new ServiceException("非法路径");
        }

        Path profile = Path.of(TaskForgeConfig.getProfile()).toAbsolutePath().normalize();
        Path target = profile.resolve(path).normalize();
        // 必须仍在 profile 之下
        if (!target.startsWith(profile)) {
            throw new ServiceException("非法路径");
        }
        File file = target.toFile();
        if (!file.exists() || !file.isFile()) {
            throw new ServiceException("文件不存在");
        }

        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition",
                "attachment; filename=" + URLEncoder.encode(file.getName(), StandardCharsets.UTF_8));
        Files.copy(target, response.getOutputStream());
    }
}
```

登录后才能调（走默认 `authenticated`）。若要匿名下头像，再单独 `permitAll`，本 Sprint 不做。

### Q4 验证

```text
合法相对路径 → 200 下载
path=../application.yml → 非法路径
```

---

## Q5 任务类型

表 `pmhub_task_type`：`id varchar(64)`、`type_name`、`sort`、审计字段。任务上已有 `task_type_id`。

### 5.1 实体

```java
package com.zhq.taskforge.project.domain;

import java.time.LocalDateTime;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

@Data
@TableName("pmhub_task_type")
public class TaskType {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String typeName;
    private Integer sort;
    private String createdBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;
    private String updatedBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedTime;
}
```

### 5.2 Mapper / Service（要点）

```java
public interface TaskTypeMapper extends BaseMapper<TaskType> { }

public interface ITaskTypeService {
    Page<TaskType> list(Long pageNum, Long pageSize, String typeName);
    void add(TaskType type);
    void edit(TaskType type);
    /** 有任务引用则拒绝 */
    void delete(List<String> ids);
}
```

删除校验：

```java
    long used = projectTaskMapper.selectCount(new LambdaQueryWrapper<ProjectTask>()
            .eq(ProjectTask::getTaskTypeId, id)
            .eq(ProjectTask::getDeleted, 0));
    if (used > 0) {
        throw new ServiceException("类型已被任务引用，不能删除");
    }
```

### 5.3 Controller `/project/taskType`

```java
@RestController
@RequestMapping("/project/taskType")
@Tag(name = "任务类型")
public class TaskTypeController {
    // GET /list、POST、PUT、DELETE /{ids}
    // 权限用 PROJECT_TASK_TYPE_*
}
```

### 5.4 任务 add 挂类型

`TaskReqVO` 加：

```java
    /** 任务类型 id，可空 */
    private String taskTypeId;
```

`ProjectTaskServiceImpl#add` 在 insert 前：

```java
        // 类型可空；传了要存在
        if (StringUtils.hasText(req.getTaskTypeId())) {
            TaskType tt = taskTypeMapper.selectById(req.getTaskTypeId());
            if (tt == null) {
                throw new ServiceException("任务类型不存在");
            }
            task.setTaskTypeId(req.getTaskTypeId());
        }
```

`edit` 同样可按需补。

### Q5 验证

```text
POST 新增类型 → list 可见
add 任务带 taskTypeId → 库里 pmhub_project_task.task_type_id 有值
删仍被引用的类型 → 失败
```

---

## Q6 模板上传

枚举和工厂**已就绪**，只缺 Executor。

对照 pmhub：`id` 是**任务 id**，查任务拿 `projectId`；同 `pt_id+type=template` 的旧文件先删库再删盘；新文件落到 `getTemplatePath()`。

```java
package com.zhq.taskforge.project.service.file;

import java.io.File;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.enums.ProjectStatusEnum;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.common.utils.file.FileUploadUtils;
import com.zhq.taskforge.project.domain.ProjectFile;
import com.zhq.taskforge.project.domain.ProjectTask;
import com.zhq.taskforge.project.domain.vo.file.FileVO;
import com.zhq.taskforge.project.mapper.ProjectFileMapper;
import com.zhq.taskforge.project.mapper.ProjectTaskMapper;

/**
 * 模板上传。Bean 名必须 = UploadTypeEnum.TEMPLATE 的 beanName。
 * <p>
 * 入参 id = 任务 id（与 pmhub 一致）。type 列存 "template"。
 */
@Service("uploadTemplateFileExecutor")
public class UploadTemplateFileExecutor extends UploadAbstractExecutor {

    @Autowired
    private ProjectTaskMapper projectTaskMapper;
    @Autowired
    private ProjectFileMapper projectFileMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public FileVO upload(MultipartFile file, String id) throws Exception {
        ProjectTask task = projectTaskMapper.selectById(id);
        if (task == null || Integer.valueOf(1).equals(task.getDeleted())) {
            throw new ServiceException("任务不存在");
        }

        // 1. 落盘到 template 目录
        String pathName = FileUploadUtils.upload(TaskForgeConfig.getTemplatePath(), file);

        // 2. 删掉该任务旧模板（库 + 磁盘）
        String templateType = ProjectStatusEnum.TEMPLATE.getStatusName(); // "template"
        List<ProjectFile> olds = projectFileMapper.selectList(new LambdaQueryWrapper<ProjectFile>()
                .eq(ProjectFile::getPtId, id)
                .eq(ProjectFile::getType, templateType)
                .eq(ProjectFile::getDeleted, 0));
        for (ProjectFile old : olds) {
            projectFileMapper.deleteById(old.getId()); // 若是逻辑删，改成 update deleted=1
            if (old.getPathName() != null) {
                File disk = new File(old.getPathName());
                if (disk.exists()) {
                    // 删失败只打日志即可；这里简单忽略
                    // noinspection ResultOfMethodCallIgnored
                    disk.delete();
                }
            }
        }

        // 3. 插入新记录
        LocalDateTime now = LocalDateTime.now();
        ProjectFile pf = new ProjectFile();
        pf.setType(templateType);
        pf.setPtId(id);
        pf.setProjectId(task.getProjectId());
        pf.setFileName(file.getOriginalFilename());
        pf.setExtension(FileUploadUtils.getExtension(file));
        pf.setFileSize(new BigDecimal(file.getSize()).divide(new BigDecimal("1024"), 2, RoundingMode.HALF_UP));
        pf.setPathName(pathName);
        pf.setFileUrl(pathName);
        pf.setUserId(SecurityUtils.getUserId());
        pf.setCreatedBy(SecurityUtils.getUsername());
        pf.setCreatedTime(now);
        pf.setUpdatedBy(SecurityUtils.getUsername());
        pf.setUpdatedTime(now);
        pf.setDeleted(0);
        projectFileMapper.insert(pf);

        FileVO vo = new FileVO();
        vo.setFileId(pf.getId());
        vo.setFileName(pf.getFileName());
        vo.setFileUrl(pathName);
        return vo;
    }
}
```

记得 `import com.zhq.taskforge.common.config.TaskForgeConfig;`。

### Q6 验证

```text
POST /project/file/upload  file=...&id=任务id&type=template
→ pmhub_project_file.type = template，pt_id = 任务 id
再传一次 → 旧模板被替换
```

---

## Q7 批量 zip 下载

计划路径：`POST /project/file/zip`，body 为 fileId 列表，须同一 `projectId`。  
缺文件跳过并记日志；一个都没有 → `R.fail`。

### 接口

`IProjectFileService`：

```java
    /**
     * 把 fileIds 打成 zip 写入 response。
     * 磁盘缺失的跳过；全部缺失抛 ServiceException。
     */
    void zipDownload(List<String> fileIds, HttpServletResponse response) throws Exception;
```

### 实现要点

```java
    @Override
    public void zipDownload(List<String> fileIds, HttpServletResponse response) throws Exception {
        if (fileIds == null || fileIds.isEmpty()) {
            throw new ServiceException("请选择文件");
        }
        List<ProjectFile> files = projectFileMapper.selectBatchIds(fileIds);
        if (files.isEmpty()) {
            throw new ServiceException("文件不存在");
        }
        // 必须属于同一个项目
        String projectId = files.get(0).getProjectId();
        for (ProjectFile f : files) {
            if (f.getDeleted() != null && f.getDeleted() == 1) {
                continue;
            }
            if (!projectId.equals(f.getProjectId())) {
                throw new ServiceException("只能打包同一项目下的文件");
            }
        }

        // 先收集存在的磁盘文件
        List<ProjectFile> ok = new ArrayList<>();
        for (ProjectFile f : files) {
            if (f.getDeleted() != null && f.getDeleted() == 1) {
                continue;
            }
            File disk = new File(f.getPathName());
            if (!disk.exists()) {
                // 跳过，不要 500
                // log.warn("zip skip missing file: {}", f.getId());
                continue;
            }
            ok.add(f);
        }
        if (ok.isEmpty()) {
            throw new ServiceException("没有可下载的物理文件");
        }

        response.setContentType("application/zip");
        String name = URLEncoder.encode("files.zip", StandardCharsets.UTF_8).replace("+", "%20");
        response.setHeader("Content-Disposition", "attachment;filename*=utf-8''" + name);

        try (ZipOutputStream zos = new ZipOutputStream(response.getOutputStream())) {
            Set<String> usedNames = new HashSet<>();
            for (ProjectFile f : ok) {
                String entryName = f.getFileName() == null ? f.getId() : f.getFileName();
                // 重名加后缀，避免 ZipEntry 冲突
                if (!usedNames.add(entryName)) {
                    entryName = f.getId() + "_" + entryName;
                }
                zos.putNextEntry(new ZipEntry(entryName));
                Files.copy(Path.of(f.getPathName()), zos);
                zos.closeEntry();
            }
        }
    }
```

### Controller

```java
    @PostMapping("/zip")
    @Operation(summary = "批量打包下载")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_FILE_LIST + "')")
    public void zip(@RequestBody ProjectFileIdsVO req, HttpServletResponse response) throws Exception {
        projectFileService.zipDownload(req.getFileIds(), response);
    }
```

### Q7 验证

```text
两个同项目 fileId → 得到 zip
混两个项目 → 报错
id 磁盘不存在 → 跳过；全不存在 → R/异常提示
```

---

## Q8 项目日志

任务侧 `/project/task/log/list` 继续只查 `type=task` 且 `pt_id=任务id`。  
本步：`POST /project/log/list`，按 `projectId`（可选 `logType`）分页。

### VO

```java
@Data
public class ProjectLogReqVO {
    private String projectId;
    /** 1 动态 / 2 交付物 / 3 评论；null=全部 */
    private Integer logType;
    private Long pageNum = 1L;
    private Long pageSize = 10L;
}
```

可复用已有 `TaskLogVO`（含 nickName）或简单返回 `ProjectLog`。建议复用 `TaskLogVO`，Mapper 加方法：

```java
    IPage<TaskLogVO> selectProjectLogPage(Page<?> page,
            @Param("projectId") String projectId,
            @Param("logType") Integer logType);
```

XML 大致：

```xml
<select id="selectProjectLogPage" resultType="...TaskLogVO">
  SELECT l.*, u.nick_name AS nickName
  FROM pmhub_project_log l
  LEFT JOIN sys_user u ON l.user_id = u.user_id
  WHERE l.project_id = #{projectId}
  <if test="logType != null">
    AND l.log_type = #{logType}
  </if>
  ORDER BY l.created_time DESC
</select>
```

### Controller

```java
@RestController
@RequestMapping("/project/log")
public class ProjectLogController {
    @PostMapping("/list")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_LOG_LIST + "')")
    public R<IPage<TaskLogVO>> list(@RequestBody ProjectLogReqVO req) {
        return R.ok(projectLogService.list(req));
    }
}
```

### Q8 验证

```text
POST /project/log/list {"projectId":"...","pageNum":1,"pageSize":10}
→ 含该项目下 task / project 各类日志
logType=3 → 只剩评论
```

---

## Q9 任务认领（不是流程 claim）

```text
POST /project/task/claim
body: { "taskId": "..." }
```

### Service

```java
    /**
     * 认领待认领任务：
     * 1) status 必须是 4（NO_CLAIMED）
     * 2) 当前用户若还不是 type=task 成员则 insert（creator=0）
     * 3) status → 0 未开始；userId → 当前用户（执行人）
     * 4) 写日志 operateType=claimTask
     */
    void claim(String taskId);
```

```java
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void claim(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            throw new ServiceException("任务ID不能为空");
        }
        ProjectTask task = projectTaskMapper.selectById(taskId);
        if (task == null || Integer.valueOf(1).equals(task.getDeleted())) {
            throw new ServiceException("任务不存在");
        }
        if (!ProjectTaskStatusEnum.NO_CLAIMED.getStatus().equals(task.getStatus())) {
            throw new ServiceException("只有待认领的任务才能认领");
        }

        Long uid = SecurityUtils.getUserId();
        // 已是成员？
        Long cnt = projectMemberMapper.selectCount(new LambdaQueryWrapper<ProjectMember>()
                .eq(ProjectMember::getPtId, taskId)
                .eq(ProjectMember::getType, "task")
                .eq(ProjectMember::getUserId, uid));
        if (cnt == null || cnt == 0) {
            insertMember(taskId, 0, uid); // 已有私有方法
        }

        ProjectTask upd = new ProjectTask();
        upd.setId(taskId);
        upd.setStatus(ProjectTaskStatusEnum.NO_STARTED.getStatus());
        upd.setUserId(uid);
        upd.setUpdatedBy(SecurityUtils.getUsername());
        upd.setUpdatedTime(LocalDateTime.now());
        projectTaskMapper.updateById(upd);

        saveLog("claimTask", taskId, task.getProjectId(), task.getTaskName(), "认领了任务", null);
    }
```

### Controller

```java
    @PostMapping("/claim")
    @Operation(summary = "认领任务（待认领→未开始）")
    @Log(title = "任务管理", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_TASK_CLAIM + "','"
            + PermissionConstants.PROJECT_TASK_EDIT + "')")
    public R<Void> claim(@RequestBody TaskReqVO req) {
        projectTaskService.claim(req.getTaskId());
        return R.ok();
    }
```

造数据：把某条任务 `status` 改成 `4` 再测。

### Q9 验证

```text
status≠4 → 拒绝
status=4 → 成功；成员表有当前用户；status=0；日志 claimTask
再 claim 一次 → 拒绝（已不是待认领）
```

---

## 收尾：验收对照计划 §1

- [ ] 用户 Excel 往返（存在更新昵称手机 / 不存在插入）
- [ ] 角色分配：未分配 → 保存 → 已分配；`sys_user_role` 正确
- [ ] 头像后 profile 有地址
- [ ] 注册开关关闭拒绝
- [ ] 任务类型可维护，新建任务能挂上
- [ ] `type=template` 上传落库
- [ ] 项目动态与任务动态都能分页
- [ ] zip 同项目可下；认领待认领任务成功

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run
```

---

## 已知取舍

- 角色绑用户挂在 `/system/user/authRole/*`（计划），pmhub 在 `/system/role/authUser/*`；前端若抄 pmhub 路径要对一下。
- 注册默认角色写死 `2`；库没有则改常量。
- 模板上传入参是**任务 id**（pmhub）；计划写「项目 id 或约定 id」时以 pmhub 为准。
- zip 直接写 response 流，不要再包一层 `R.ok`（和单文件 download 一样）。
- `BusinessType.GRANT` 若枚举没有就用 `UPDATE`。
