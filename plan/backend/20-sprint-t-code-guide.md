# Sprint T 完整代码指南（T0–T4）

> 配套计划：[20-sprint-t-public-file.md](./20-sprint-t-public-file.md)  
> 前端对齐：[../frontend/14-sprint-public-file.md](../frontend/14-sprint-public-file.md)  
> 用法：按 T0 → T1 → … → T4 顺序敲。每步末尾有「验证」，通过再进下一步。  
> 包名：`com.zhq.taskforge.project`；对照只读：`E:\pmhub-boot`（公开树里几乎没有 PublicFile 类）。

---

## 先看清楚的几件事（写之前必读）

| 现状 | 影响 | 本指南处理 |
|------|------|------------|
| `pmhub_public_file` **没有** `parent_id`、文件夹标记 | 计划要「网盘目录」 | T0 **ALTER** 加 `parent_id`、`file_type`（0 文件 / 1 文件夹） |
| `pmhub_public_file_link` 在 pmhub 注释里是「文件引用关联」，**没有** token / 过期 / 停用 | 计划要「分享链接」 | T0 **ALTER** 加 `token`、`expire_time`、`status`；`file_id` 挂文件；`object_type` 固定 `share` |
| `pmhub_public_file_cache` 列几乎和 file 表一样，**没有**计数字段 | T3 要访问计数 | T0 **ALTER** 加 `file_id`、`hit_count`；打开成功后 upsert +1 |
| 全局 `logic-delete-field: deleted` | `updateById` 改不了 `deleted` | 软删用 **`deleteById`**；文件还要删磁盘（见 T1） |
| 磁盘目录不能和项目附件混 | 路径污染 | `TaskForgeConfig.getPublicPath()` → `{profile}/public` |
| 分享打开要匿名 | Security 默认全要登录 | `SecurityConfig` 增加 `/public/link/open` **permitAll** |
| 下载：登录用户只能下自己的；超管例外 | T4 | `SecurityUtils.isAdmin(userId)`（userId==1）放行 |

**文件夹怎么落盘**：mkdir **只插库行**，不在磁盘建空文件夹；真正文件仍按日期路径落在 `{profile}/public/yyyy/MM/dd/...`。这样删文件夹时只拦「有子项」，不必扫磁盘空目录。

改了 common / project / framework 后：

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run "-Dspring-boot.run.profiles=dev"
```

最终文件清单（✚ 新建，✎ 修改）：

```text
sql/
  ✚ sprint-t-public-file.sql          # ALTER + 可选菜单
  ✚ sprint-t-public-file-menu.sql

taskforge-common
  ✎ config/TaskForgeConfig.java       # getPublicPath()
  ✎ utils/file/FileUploadUtils.java   # uploadPublicFile()
  ✎ constants/PermissionConstants.java

taskforge-framework
  ✎ config/SecurityConfig.java        # /public/link/open permitAll

taskforge-project
  ✚ domain/PublicFile.java
  ✚ domain/PublicFileLink.java
  ✚ domain/PublicFileCache.java
  ✚ domain/vo/PublicFileQueryVO.java / PublicFileVO.java / PublicFileLinkVO.java ...
  ✚ mapper/PublicFileMapper.java / PublicFileLinkMapper.java / PublicFileCacheMapper.java
  ✚ service/IPublicFileService + impl
  ✚ service/IPublicFileLinkService + impl

taskforge-admin/.../controller/project/
  ✚ PublicFileController.java         # /public/file/*
  ✚ PublicFileLinkController.java     # /public/link/*
```

---

## T0 改表 + 配置 + 权限骨架

### 0.1 DDL（必须先跑）

原表不够用，**跟列走不够就补列**（和 Sprint S 同一思路）：

```sql
-- sql/sprint-t-public-file.sql
-- 网盘目录
ALTER TABLE `pmhub_public_file`
  ADD COLUMN `parent_id` varchar(64) DEFAULT NULL COMMENT '父文件夹id，空=根' AFTER `id`,
  ADD COLUMN `file_type` tinyint NOT NULL DEFAULT 0 COMMENT '0文件 1文件夹' AFTER `parent_id`;

CREATE INDEX `idx_public_file_parent` ON `pmhub_public_file` (`parent_id`, `create_by`, `deleted`);

-- 分享链接（在「关联表」上长出分享能力）
ALTER TABLE `pmhub_public_file_link`
  ADD COLUMN `token` varchar(64) DEFAULT NULL COMMENT '分享token' AFTER `file_id`,
  ADD COLUMN `expire_time` datetime DEFAULT NULL COMMENT '过期时间' AFTER `token`,
  ADD COLUMN `status` tinyint NOT NULL DEFAULT 0 COMMENT '0正常 1停用' AFTER `expire_time`;

CREATE UNIQUE INDEX `uk_public_link_token` ON `pmhub_public_file_link` (`token`);

-- 访问计数
ALTER TABLE `pmhub_public_file_cache`
  ADD COLUMN `file_id` varchar(64) DEFAULT NULL COMMENT '对应 public_file.id' AFTER `id`,
  ADD COLUMN `hit_count` bigint NOT NULL DEFAULT 0 COMMENT '打开次数' AFTER `file_id`;

CREATE UNIQUE INDEX `uk_public_cache_file` ON `pmhub_public_file_cache` (`file_id`);
```

> MySQL 若不支持一次多 ADD，拆成多条 `ALTER ... ADD COLUMN`；列已存在就跳过。

### 0.2 TaskForgeConfig + FileUploadUtils

```java
// TaskForgeConfig.java 追加
/** 公共网盘目录：{profile}/public，勿与 project/task 混用 */
public static String getPublicPath() {
    return getProfile() + "/public";
}
```

```java
// FileUploadUtils.java 追加
public static String uploadPublicFile(MultipartFile file) throws IOException {
    return upload(TaskForgeConfig.getPublicPath(), file);
}
```

### 0.3 权限常量

```java
/** 公共网盘（Sprint T） */
public static final String PUBLIC_FILE_LIST = "public:file:list";
public static final String PUBLIC_FILE_UPLOAD = "public:file:upload";
public static final String PUBLIC_FILE_MKDIR = "public:file:mkdir";
public static final String PUBLIC_FILE_RENAME = "public:file:rename";
public static final String PUBLIC_FILE_REMOVE = "public:file:remove";
public static final String PUBLIC_FILE_DOWNLOAD = "public:file:download";
public static final String PUBLIC_LINK_LIST = "public:link:list";
public static final String PUBLIC_LINK_CREATE = "public:link:create";
public static final String PUBLIC_LINK_DISABLE = "public:link:disable";
```

菜单 SQL 可后补（admin userId=1 走 `selectPermsAll`，有菜单 perms 即可；联调可先给 admin 插 F 按钮）。

### 0.4 Security 白名单

```java
// SecurityConfig authorizeHttpRequests 里 permitAll 增加一行：
"/public/link/open"
```

**验证**：表结构 `DESC` 能看到新列；工程能编译（实体还未写也行）。

---

## T1 公共文件（目录 + 上传 + 下载）

### 1.1 实体

```java
package com.zhq.taskforge.project.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Data;

/**
 * 公共网盘条目。表 pmhub_public_file。
 * <p>
 * file_type：0 文件（有 path_name）/ 1 文件夹（path_name、file_url 可写占位 "-"，extension=dir）。
 * 软删依赖全局 logic-delete；删文件时还要删磁盘，见 Service。
 */
@Data
@TableName("pmhub_public_file")
public class PublicFile implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int TYPE_FILE = 0;
    public static final int TYPE_DIR = 1;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 父文件夹；null/空 = 用户根目录 */
    private String parentId;

    private Integer fileType;

    private String fileName;

    private Long fileSize;

    private String extension;

    /** 相对访问路径或占位；下载主要靠 path_name */
    private String fileUrl;

    /** 磁盘绝对路径；文件夹可写 "-" */
    private String pathName;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    /** 0 未删 / 1 已删（全局 logic-delete） */
    private Integer deleted;
}
```

```java
@Data
public class PublicFileQueryVO {
    private String parentId; // 空=根
    // 本 Sprint list 按「当前用户」过滤，不必分页；要分页可加 pageNum/pageSize
}

@Data
public class PublicFileVO {
    private String id;
    private String parentId;
    private Integer fileType;
    private String fileName;
    private Long fileSize;
    private String extension;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
}
```

Mapper：`BaseMapper<PublicFile>` 即可。

### 1.2 Service 接口与实现要点

```java
public interface IPublicFileService {
    List<PublicFileVO> list(String parentId);
    PublicFileVO mkdir(String parentId, String folderName);
    PublicFileVO upload(String parentId, MultipartFile file) throws Exception;
    void rename(String id, String newName);
    void delete(String id) throws Exception;
    void download(String id, HttpServletResponse response) throws Exception;
}
```

实现思路（注释版骨架，关键逻辑请照着写全）：

```java
@Service
public class PublicFileServiceImpl implements IPublicFileService {

    @Autowired
    private PublicFileMapper publicFileMapper;

    @Override
    public List<PublicFileVO> list(String parentId) {
        String user = SecurityUtils.getUsername();
        String pid = blankToNull(parentId);
        // 1. 若 pid 非空：校验该文件夹存在、未删、且 create_by=自己（或超管）
        // 2. 查 deleted=0（logic-delete 会自动带）且 parent_id 匹配、create_by=user
        //    parent 为根时：parent_id is null OR parent_id=''
        // 3. 文件夹排前面，再按 create_time desc
        // 4. 转 VO 返回
        return List.of(); // 【学员填写】
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PublicFileVO mkdir(String parentId, String folderName) {
        if (!StringUtils.hasText(folderName)) {
            throw new ServiceException("文件夹名不能为空");
        }
        String user = SecurityUtils.getUsername();
        String pid = blankToNull(parentId);
        assertParentOwned(pid, user);

        // 同一父目录下同名拒绝（含文件夹与文件）
        assertNameUnique(pid, user, folderName, null);

        PublicFile row = new PublicFile();
        row.setParentId(pid);
        row.setFileType(PublicFile.TYPE_DIR);
        row.setFileName(folderName.trim());
        row.setFileSize(0L);
        row.setExtension("dir");
        // 表字段 NOT NULL：文件夹用占位，避免违反约束
        row.setFileUrl("-");
        row.setPathName("-");
        row.setCreateBy(user);
        row.setCreateTime(LocalDateTime.now());
        row.setUpdateBy(user);
        row.setUpdateTime(LocalDateTime.now());
        row.setDeleted(0);
        publicFileMapper.insert(row);
        return toVo(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PublicFileVO upload(String parentId, MultipartFile file) throws Exception {
        String user = SecurityUtils.getUsername();
        String pid = blankToNull(parentId);
        assertParentOwned(pid, user);

        String original = file.getOriginalFilename();
        assertNameUnique(pid, user, original, null);

        // 落盘到 public 目录，返回绝对路径
        String absPath = FileUploadUtils.uploadPublicFile(file);
        String ext = FileUploadUtils.getExtension(file);

        PublicFile row = new PublicFile();
        row.setParentId(pid);
        row.setFileType(PublicFile.TYPE_FILE);
        row.setFileName(original);
        row.setFileSize(file.getSize());
        row.setExtension(ext);
        row.setPathName(absPath);
        // file_url 可存相对片段或直接存 id，下载不依赖它
        row.setFileUrl("/public/file/download?id=" /* 插入后补 id 也可先写临时 */);
        row.setCreateBy(user);
        row.setCreateTime(LocalDateTime.now());
        row.setUpdateBy(user);
        row.setUpdateTime(LocalDateTime.now());
        row.setDeleted(0);
        publicFileMapper.insert(row);
        // 可选：再 update fileUrl 带真实 id
        return toVo(row);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void rename(String id, String newName) {
        // 1. 查出记录，校验归属
        // 2. 同级改名唯一
        // 3. 只改 fileName + update_*
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String id) throws Exception {
        PublicFile row = requireOwned(id);
        if (PublicFile.TYPE_DIR == row.getFileType()) {
            Long children = publicFileMapper.selectCount(new LambdaQueryWrapper<PublicFile>()
                    .eq(PublicFile::getParentId, id));
            if (children != null && children > 0) {
                throw new ServiceException("文件夹非空，无法删除");
            }
            // 文件夹无磁盘实体：直接 deleteById 软删
            publicFileMapper.deleteById(id);
            return;
        }
        // 文件：先软删库，再删磁盘（磁盘失败可打日志，避免脏文件占盘）
        publicFileMapper.deleteById(id);
        if (StringUtils.hasText(row.getPathName()) && !"-".equals(row.getPathName())) {
            java.nio.file.Files.deleteIfExists(java.nio.file.Path.of(row.getPathName()));
        }
    }

    @Override
    public void download(String id, HttpServletResponse response) throws Exception {
        PublicFile row = publicFileMapper.selectById(id);
        if (row == null || PublicFile.TYPE_DIR == row.getFileType()) {
            throw new ServiceException("文件不存在");
        }
        // T4：非本人且非超管 → 拒绝
        Long uid = SecurityUtils.getUserId();
        if (!SecurityUtils.isAdmin(uid)
                && !SecurityUtils.getUsername().equals(row.getCreateBy())) {
            throw new ServiceException("无权下载他人文件");
        }
        File disk = new File(row.getPathName());
        if (!disk.exists()) {
            throw new ServiceException("磁盘文件不存在");
        }
        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition",
                "attachment; filename=" + URLEncoder.encode(row.getFileName(), StandardCharsets.UTF_8));
        Files.copy(disk.toPath(), response.getOutputStream());
    }

    /** parentId 非空时，父节点必须是「自己的文件夹」 */
    private void assertParentOwned(String parentId, String username) {
        if (!StringUtils.hasText(parentId)) {
            return;
        }
        PublicFile parent = publicFileMapper.selectById(parentId);
        if (parent == null || PublicFile.TYPE_DIR != parent.getFileType()) {
            throw new ServiceException("父文件夹不存在");
        }
        if (!SecurityUtils.isAdmin(SecurityUtils.getUserId())
                && !username.equals(parent.getCreateBy())) {
            throw new ServiceException("无权使用他人文件夹");
        }
    }

    // requireOwned / assertNameUnique / blankToNull / toVo → 【学员填写】
}
```

### 1.3 Controller

```java
@RestController
@RequestMapping("/public/file")
@Tag(name = "公共网盘")
public class PublicFileController {

    @Autowired
    private IPublicFileService publicFileService;

    /** body: { "parentId": null } */
    @PostMapping("/list")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_LIST + "')")
    public R<List<PublicFileVO>> list(@RequestBody PublicFileQueryVO query) {
        return R.ok(publicFileService.list(query == null ? null : query.getParentId()));
    }

    @PostMapping("/mkdir")
    @Log(title = "公共网盘", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_MKDIR + "')")
    public R<PublicFileVO> mkdir(@RequestBody Map<String, String> body) {
        return R.ok(publicFileService.mkdir(body.get("parentId"), body.get("folderName")));
    }

    @PostMapping("/upload")
    @Log(title = "公共网盘", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_UPLOAD + "')")
    public R<PublicFileVO> upload(@RequestParam("file") MultipartFile file,
            @RequestParam(value = "parentId", required = false) String parentId) throws Exception {
        return R.ok(publicFileService.upload(parentId, file));
    }

    @PostMapping("/rename")
    @Log(title = "公共网盘", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_RENAME + "')")
    public R<Void> rename(@RequestBody Map<String, String> body) {
        publicFileService.rename(body.get("id"), body.get("fileName"));
        return R.ok();
    }

    @PostMapping("/delete")
    @Log(title = "公共网盘", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_REMOVE + "')")
    public R<Void> delete(@RequestBody Map<String, String> body) throws Exception {
        publicFileService.delete(body.get("id"));
        return R.ok();
    }

    @GetMapping("/download")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_FILE_DOWNLOAD + "')")
    public void download(@RequestParam("id") String id, HttpServletResponse response) throws Exception {
        publicFileService.download(id, response);
    }
}
```

**验证**：

```text
POST /public/file/mkdir  { "folderName": "docs" }
POST /public/file/upload  multipart: file + parentId=上面文件夹id
POST /public/file/list    { "parentId": "..." } → 能看到文件
GET  /public/file/download?id=文件id → 能下
再 mkdir 子文件夹后删父文件夹 → 「文件夹非空」
```

---

## T2 分享链接

### 2.1 实体

```java
@Data
@TableName("pmhub_public_file_link")
public class PublicFileLink implements Serializable {

    public static final String OBJECT_TYPE_SHARE = "share";
    public static final int STATUS_OK = 0;
    public static final int STATUS_DISABLED = 1;

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 可冗余存 fileName 或业务对象；分享场景可写 fileId 或留空 */
    private String objectId;

    private String objectType;

    private String fileId;

    /** 对外打开用的随机串 */
    private String token;

    private LocalDateTime expireTime;

    /** 0 正常 / 1 停用 */
    private Integer status;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer deleted;
}
```

### 2.2 Service

```java
public interface IPublicFileLinkService {
    PublicFileLinkVO create(String fileId, LocalDateTime expireTime);
    List<PublicFileLinkVO> listMine();
    void disable(String id);
    /** 匿名打开：校验后写 response，并触发 T3 计数 */
    void openByToken(String token, HttpServletResponse response) throws Exception;
}
```

```java
@Service
public class PublicFileLinkServiceImpl implements IPublicFileLinkService {

    @Autowired private PublicFileLinkMapper linkMapper;
    @Autowired private PublicFileMapper fileMapper;
    @Autowired private IPublicFileCacheService cacheService; // T3，可先 no-op

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PublicFileLinkVO create(String fileId, LocalDateTime expireTime) {
        // 1. 文件必须存在、是文件不是文件夹、归属当前用户
        // 2. expireTime 空则 now+7天
        // 3. token = UUID 去横线（或 SecureRandom）
        // 4. object_type=share，object_id 可=fileId，status=0
        // 5. insert 返回 VO（含 token，前端拼 /share?token=）
        return null; // 【学员填写】
    }

    @Override
    public List<PublicFileLinkVO> listMine() {
        // create_by = 当前用户，deleted=0，按 create_time desc
        return List.of();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void disable(String id) {
        PublicFileLink link = linkMapper.selectById(id);
        if (link == null) {
            throw new ServiceException("链接不存在");
        }
        if (!SecurityUtils.getUsername().equals(link.getCreateBy())
                && !SecurityUtils.isAdmin(SecurityUtils.getUserId())) {
            throw new ServiceException("无权停用");
        }
        link.setStatus(PublicFileLink.STATUS_DISABLED);
        link.setUpdateBy(SecurityUtils.getUsername());
        link.setUpdateTime(LocalDateTime.now());
        linkMapper.updateById(link);
    }

    @Override
    public void openByToken(String token, HttpServletResponse response) throws Exception {
        if (!StringUtils.hasText(token)) {
            throw new ServiceException("链接无效");
        }
        PublicFileLink link = linkMapper.selectOne(new LambdaQueryWrapper<PublicFileLink>()
                .eq(PublicFileLink::getToken, token)
                .last("limit 1"));
        // 按计划顺序拒绝：
        if (link == null) {
            throw new ServiceException("链接不存在");
        }
        if (PublicFileLink.STATUS_DISABLED == link.getStatus()) {
            throw new ServiceException("链接已停用");
        }
        if (link.getExpireTime() != null && link.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new ServiceException("链接已过期");
        }
        // selectById 已过滤软删；null = 文件已删
        PublicFile file = fileMapper.selectById(link.getFileId());
        if (file == null || PublicFile.TYPE_DIR == file.getFileType()) {
            throw new ServiceException("文件已删除");
        }
        File disk = new File(file.getPathName());
        if (!disk.exists()) {
            throw new ServiceException("文件已删除");
        }

        // T3：计数（失败不影响下载）
        try {
            cacheService.hit(file.getId(), file);
        } catch (Exception ignore) {
        }

        response.setContentType("application/octet-stream");
        response.setHeader("Content-Disposition",
                "attachment; filename=" + URLEncoder.encode(file.getFileName(), StandardCharsets.UTF_8));
        Files.copy(disk.toPath(), response.getOutputStream());
    }
}
```

### 2.3 Controller（注意 open 无鉴权）

```java
@RestController
@RequestMapping("/public/link")
@Tag(name = "公共文件分享")
public class PublicFileLinkController {

    @Autowired
    private IPublicFileLinkService linkService;

    @PostMapping("/create")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_LINK_CREATE + "')")
    public R<PublicFileLinkVO> create(@RequestBody Map<String, Object> body) {
        String fileId = (String) body.get("fileId");
        LocalDateTime expire = null; // 可从 body.expireTime 解析
        return R.ok(linkService.create(fileId, expire));
    }

    @GetMapping("/list")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_LINK_LIST + "')")
    public R<List<PublicFileLinkVO>> list() {
        return R.ok(linkService.listMine());
    }

    @PostMapping("/disable")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PUBLIC_LINK_DISABLE + "')")
    public R<Void> disable(@RequestBody Map<String, String> body) {
        linkService.disable(body.get("id"));
        return R.ok();
    }

    /**
     * 匿名下载。不要加 @PreAuthorize；靠 SecurityConfig permitAll。
     * 失败时 GlobalExceptionHandler 返回 JSON，前端公开页据此提示「链接无效」。
     */
    @GetMapping("/open")
    public void open(@RequestParam("token") String token, HttpServletResponse response) throws Exception {
        linkService.openByToken(token, response);
    }
}
```

**验证**：

```text
对「自己的文件」POST /public/link/create → 拿到 token
浏览器无 Cookie 访问 GET /public/link/open?token=xxx → 下载成功
POST /public/link/disable { id } 后再 open → 「链接已停用」
把 expire_time 改到过去再 open → 「链接已过期」
软删文件后再 open → 「文件已删除」
```

---

## T3 访问计数

```java
@Data
@TableName("pmhub_public_file_cache")
public class PublicFileCache {
    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String fileId;
    private Long hitCount;
    // 表上其它 NOT NULL 列：首次 insert 时从 PublicFile 抄一份 file_name/extension/...
    private String fileName;
    private Long fileSize;
    private String extension;
    private String fileUrl;
    private String pathName;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer deleted;
}
```

```java
public interface IPublicFileCacheService {
    void hit(String fileId, PublicFile fileMeta);
}

@Service
public class PublicFileCacheServiceImpl implements IPublicFileCacheService {

    @Autowired
    private PublicFileCacheMapper cacheMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void hit(String fileId, PublicFile fileMeta) {
        PublicFileCache row = cacheMapper.selectOne(new LambdaQueryWrapper<PublicFileCache>()
                .eq(PublicFileCache::getFileId, fileId)
                .last("limit 1"));
        if (row == null) {
            row = new PublicFileCache();
            row.setFileId(fileId);
            row.setHitCount(1L);
            row.setFileName(fileMeta.getFileName());
            row.setFileSize(fileMeta.getFileSize());
            row.setExtension(fileMeta.getExtension());
            row.setFileUrl(fileMeta.getFileUrl());
            row.setPathName(fileMeta.getPathName());
            row.setCreateBy("system");
            row.setCreateTime(LocalDateTime.now());
            row.setUpdateBy("system");
            row.setUpdateTime(LocalDateTime.now());
            row.setDeleted(0);
            cacheMapper.insert(row);
        } else {
            row.setHitCount((row.getHitCount() == null ? 0L : row.getHitCount()) + 1);
            row.setUpdateTime(LocalDateTime.now());
            cacheMapper.updateById(row);
        }
    }
}
```

> 并发下 +1 可能丢次数；MVP 可接受。要严谨可用 `UPDATE ... SET hit_count = hit_count + 1`。

**验证**：连续 open 同一 token 两次，查 `pmhub_public_file_cache.hit_count` ≥ 2。

---

## T4 权限核对 + 菜单

### 4.1 用例

| 场景 | 期望 |
|------|------|
| 用户 A 上传，用户 B `GET /public/file/download?id=` | 失败「无权下载他人文件」 |
| 同一文件 A 建分享，B **未登录** open | 成功下载 |
| A 停用链接后再 open | 失败 |
| A 删文件后再 open | 失败 |

本地若只有 admin：可临时用第二个用户，或把某条 `create_by` 改成别人再测 download。

### 4.2 菜单（可选 SQL）

```sql
-- sql/sprint-t-public-file-menu.sql（示例）
-- 目录「公共网盘」+ 页面 public/file/index + 按钮 perms 对齐 PermissionConstants
-- admin 依赖 selectPermsAll：插入 sys_menu.perms 后重新登录即可
```

---

## 前端怎么接（对照 F14，本指南不展开完整 Vue）

```text
taskforge-ui/src/
  api/public/file.js      # list/upload/mkdir/rename/delete/download(blob)
  api/public/link.js      # create/list/disable；open 用独立 axios 或 skipAuthRedirect
  views/public/file/index.vue
  views/public/share/index.vue   # meta.public=true，常量路由 /share
```

公开页注意：`request` 拦截器遇到 401 会跳登录；`/public/link/open` 失败应是业务 JSON（未登录也会 200+code 或 500 message），在页面上展示「链接无效」，不要跳到登录页。

复制链接：`` `${location.origin}/share?token=${token}` ``。

---

## 验收清单（打勾后再开前端 14 或下一 Sprint）

- [ ] 上传后 list 可见，登录可 download  
- [ ] 非空文件夹删不掉；文件删除后库软删 + 磁盘文件没了  
- [ ] 分享未登录能下；过期 / 停用 / 文件已删均有明确文案  
- [ ] 用户 B 不能直接 download 用户 A 的文件  
- [ ] open 成功后 cache.hit_count 增加  

---

## 和 pmhub 原表的关系（复习）

pmhub 这三张表更像「无归属上传 + 引用关联 + 缓存副本」，**不是**完整网盘产品。TaskForge Sprint T 按学习计划补列实现「目录 + 分享 + 计数」；注释和 DDL 写清「为何改表」，面试/总结时也好讲。
