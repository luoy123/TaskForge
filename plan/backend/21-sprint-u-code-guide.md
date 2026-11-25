# Sprint U 完整代码指南（与仓库实装对齐）

> 配套计划：[21-sprint-u-oa-message.md](./21-sprint-u-oa-message.md)  
> 前端对齐：[../frontend/17-sprint-message.md](../frontend/17-sprint-message.md)  
> **状态（2026-11-25）**：U0–U4 **均已落地并联调**；§U4 与仓库一致（`OAuth2Controller` / `OAuth2ServiceImpl` / `sql/sprint-u-oauth2.sql`）。  
> 对照只读：`E:\pmhub-boot`（`WXBizMsgCrypt` / `CallbackController` / `OAuth2ServiceImpl` / `SysLoginController` 的 `/sso/oauth2/*`）。  
> **不做**：RocketMQ、企微模板卡片、真实 HTTP 发消息、刷新令牌、第三方开户。

与旧版指南的主要差别（读代码时别再抄旧段落）：

| 旧指南 | 现仓库 |
|--------|--------|
| U3 GET 用「token+timestamp+nonce」三参 SHA1，明文回 `echostr` | **安全密文模式**：四参 `SHA1(token,timestamp,nonce,echostr)` + AES 解密 + 校验 `corpId`，返回**明文** |
| DDL 里顺带改 `oauth2.redirect_uri` | U4 未做，**sql 只改 message_deal** |
| Security 预放 `/oauth2/token` | 目前只放行 `/oa/wx/callback` |
| 审批消息写法较绕 | `finish` 后调用 `notifyInitiator(process, processInstanceId, passed)`，bizId 用入参里的实例 id |

---

## 先看清楚

| 现状 | 处理 |
|------|------|
| `pmhub_task_message_deal` 原列不够当收件箱 | ALTER 补列；实体 `SiteMessage` |
| `pmhub_project_task_notify` | 仍给 `TaskNotifyJob`；收件箱不走它 |
| 发消息 | `MessageSender.send` 同步 insert；`wx.cp.enabled=true` 时走 `WxMessageSender`（先落库再打占位日志） |
| `complete` 中间节点也会走 | 通过/驳回消息挂在 `WfBizStatusSync.onApproved` / `onRejected` |
| 企微回调要密文 | `WxBizMsgCrypt`（对照 pmhub），**禁止**明文直接回 echostr |

```powershell
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run "-Dspring-boot.run.profiles=dev"
# 密文验签单测
mvn -pl taskforge-oa test -Dtest=WxBizMsgCryptTest
```

### 文件清单（U0–U3 已存在）

```text
sql/
  ✚ sprint-u-oa-message.sql

taskforge-oa/                         # ✚ 新模块（父 POM / dependencyManagement 已挂）
  ✚ pom.xml
  ✚ domain/SiteMessage.java
  ✚ mapper/SiteMessageMapper.java
  ✚ service/MessageSender.java
  ✚ service/ISiteMessageService.java
  ✚ service/impl/SiteMessageServiceImpl.java
  ✚ service/impl/DbMessageSender.java
  ✚ service/impl/WxMessageSender.java
  ✚ config/WxCpProperties.java
  ✚ exception/AesException.java
  ✚ utils/wx/WxBizMsgCrypt.java
  ✚ utils/wx/SHA1.java
  ✚ utils/wx/PKCS7Encoder.java
  ✚ test/.../WxBizMsgCryptTest.java

taskforge-admin
  ✚ controller/oa/SiteMessageController.java
  ✚ controller/oa/WxCallbackController.java
  ✎ TaskForgeApplication.java          # MapperScan 加 oa.mapper
  ✎ application-dev.yml                 # wx.cp.*（密钥勿推公开仓）
  ✎ pom.xml                             # 依赖 taskforge-oa

taskforge-project
  ✎ pom.xml / ProjectTaskServiceImpl.add / TaskOverdueJob

taskforge-workflow
  ✎ pom.xml / WfBizStatusSync

taskforge-framework
  ✎ SecurityConfig                      # /oa/wx/callback permitAll

taskforge-common
  ✎ PermissionConstants                 # oa:message:list / read
```

---

## U0 模块 + DDL + 权限

### 0.1 DDL（已跑；与 `sql/sprint-u-oa-message.sql` 一致）

```sql
ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `user_id` bigint DEFAULT NULL COMMENT '接收人用户id' AFTER `assignee`;
ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `title` varchar(200) DEFAULT NULL COMMENT '标题' AFTER `user_id`;
ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `content` varchar(1000) DEFAULT NULL COMMENT '正文' AFTER `title`;
ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `read_flag` tinyint NOT NULL DEFAULT 0 COMMENT '0未读 1已读' AFTER `content`;
ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `biz_type` varchar(32) DEFAULT NULL COMMENT 'task_assign/task_overdue/approve_pass/approve_reject' AFTER `read_flag`;
ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `biz_id` varchar(64) DEFAULT NULL COMMENT '业务id' AFTER `biz_type`;
ALTER TABLE `pmhub_task_message_deal`
  ADD COLUMN `created_time` datetime DEFAULT NULL COMMENT '创建时间' AFTER `biz_id`;

CREATE INDEX `idx_site_msg_user_read` ON `pmhub_task_message_deal` (`user_id`, `read_flag`, `created_time`);
```

### 0.2 模块依赖

根 `pom.xml`：`<module>taskforge-oa</module>` + `dependencyManagement` 中 `taskforge-oa`。  
`taskforge-admin` / `project` / `workflow` 的 pom 增加对 `taskforge-oa` 的依赖。  
`taskforge-oa` 自身依赖：`mybatis-plus`、`lombok`、`spring-boot-starter`、`taskforge-common`；测试用 `spring-boot-starter-test`。

`TaskForgeApplication`：

```java
@MapperScan({
        "com.zhq.taskforge.system.mapper",
        "com.zhq.taskforge.project.mapper",
        "com.zhq.taskforge.workflow.mapper",
        "com.zhq.taskforge.quartz.mapper",
        "com.zhq.taskforge.generator.mapper",
        "com.zhq.taskforge.materials.mapper",
        "com.zhq.taskforge.oa.mapper"
})
```

`PermissionConstants`：

```java
public static final String OA_MESSAGE_LIST = "oa:message:list";
public static final String OA_MESSAGE_READ = "oa:message:read";
```

`SecurityConfig` permitAll 增加：`"/oa/wx/callback"`（与 `/public/link/open` 并列）。

### 0.3 配置（`application-dev.yml`）

```yaml
# 企业微信（本地开发；密钥勿提交到公开仓库）
wx:
  cp:
    enabled: true          # false 时不创建 WxMessageSender，只剩 DbMessageSender
    corp-id: "你的corpId"
    agent-id: 1000002
    secret: "你的secret"
    token: "你的回调token"
    aes-key: "你的EncodingAESKey43位"
```

Relaxed binding：`corp-id` → `corpId`，`aes-key` → `aesKey`。

---

## U1 站内消息

### 1.1 实体 / Mapper / 接口

```java
// domain/SiteMessage.java
@Data
@TableName("pmhub_task_message_deal")
public class SiteMessage implements Serializable {
    public static final int UNREAD = 0;
    public static final int READ = 1;
    public static final String BIZ_TASK_ASSIGN = "task_assign";
    public static final String BIZ_TASK_OVERDUE = "task_overdue";
    public static final String BIZ_APPROVE_PASS = "approve_pass";
    public static final String BIZ_APPROVE_REJECT = "approve_reject";

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;
    private String taskId;
    private String instanceId;
    private String assignee;
    private Long userId;
    private String title;
    private String content;
    private Integer readFlag;
    private String bizType;
    private String bizId;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;
}
```

```java
public interface SiteMessageMapper extends BaseMapper<SiteMessage> {}

public interface MessageSender {
    void send(Long userId, String title, String content, String bizType, String bizId);
}

public interface ISiteMessageService {
    List<SiteMessage> listMine();
    void markRead(List<String> ids);
}
```

### 1.2 DbMessageSender / SiteMessageServiceImpl

与仓库一致：`userId==null` 只打 warn 不抛；任务类写 `taskId`，审批类写 `instanceId`；列表 `orderByAsc(readFlag).orderByDesc(createdTime)`；已读带 `user_id` 条件。

```java
@Service
@Slf4j
public class DbMessageSender implements MessageSender {
    @Autowired
    private SiteMessageMapper siteMessageMapper;

    @Override
    public void send(Long userId, String title, String content, String bizType, String bizId) {
        if (userId == null) {
            log.warn("站内信跳过：userId 为空, bizType={}, bizId={}", bizType, bizId);
            return;
        }
        SiteMessage msg = new SiteMessage();
        msg.setUserId(userId);
        msg.setTitle(StringUtils.hasText(title) ? title : "(无标题)");
        msg.setContent(content);
        msg.setReadFlag(SiteMessage.UNREAD);
        msg.setBizType(bizType);
        msg.setBizId(bizId);
        msg.setCreatedTime(LocalDateTime.now());
        if (SiteMessage.BIZ_TASK_ASSIGN.equals(bizType) || SiteMessage.BIZ_TASK_OVERDUE.equals(bizType)) {
            msg.setTaskId(bizId);
        }
        if (SiteMessage.BIZ_APPROVE_PASS.equals(bizType) || SiteMessage.BIZ_APPROVE_REJECT.equals(bizType)) {
            msg.setInstanceId(bizId);
        }
        siteMessageMapper.insert(msg);
    }
}
```

```java
@Service
public class SiteMessageServiceImpl implements ISiteMessageService {
    @Autowired
    private SiteMessageMapper siteMessageMapper;

    @Override
    public List<SiteMessage> listMine() {
        Long uid = SecurityUtils.getUserId();
        return siteMessageMapper.selectList(new LambdaQueryWrapper<SiteMessage>()
                .eq(SiteMessage::getUserId, uid)
                .orderByAsc(SiteMessage::getReadFlag)
                .orderByDesc(SiteMessage::getCreatedTime));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void markRead(List<String> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            throw new ServiceException("请选择消息");
        }
        Long uid = SecurityUtils.getUserId();
        siteMessageMapper.update(null, new LambdaUpdateWrapper<SiteMessage>()
                .in(SiteMessage::getId, ids)
                .eq(SiteMessage::getUserId, uid)
                .eq(SiteMessage::getReadFlag, SiteMessage.UNREAD)
                .set(SiteMessage::getReadFlag, SiteMessage.READ));
    }
}
```

### 1.3 Controller

```java
@RestController
@RequestMapping("/oa/message")
public class SiteMessageController {
    @Autowired
    private ISiteMessageService siteMessageService;

    @GetMapping("/my")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.OA_MESSAGE_LIST + "', '*:*:*')")
    public R<List<SiteMessage>> my() {
        return R.ok(siteMessageService.listMine());
    }

    @PutMapping("/read")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.OA_MESSAGE_READ + "', '*:*:*')")
    public R<Void> read(@RequestBody List<String> ids) {
        siteMessageService.markRead(ids);
        return R.ok();
    }
}
```

---

## U2 接到业务

### 2.1 指派 → `task_assign`

`ProjectTaskServiceImpl.add` 中，执行人 ≠ 当前用户时：

```java
@Autowired
private MessageSender messageSender;

// 原有 insertMember / saveLog 之后：
messageSender.send(
        executorId,
        "任务指派：" + task.getTaskName(),
        "你被指派为任务执行人：" + task.getTaskName(),
        SiteMessage.BIZ_TASK_ASSIGN,
        task.getId());
```

### 2.2 逾期 → `task_overdue`

`TaskOverdueJob.scanOverdue` 批量改状态后：

```java
@Autowired
private MessageSender messageSender;

for (ProjectTask t : list) {
    if (t.getUserId() == null) {
        continue;
    }
    messageSender.send(
            t.getUserId(),
            "任务逾期：" + t.getTaskName(),
            "任务已逾期，请尽快处理：" + t.getTaskName(),
            SiteMessage.BIZ_TASK_OVERDUE,
            t.getId());
}
```

审批中任务仍被前面的 `notInSql(... approved='0')` 跳过。

### 2.3 审批 → `approve_pass` / `approve_reject`

挂在 `WfBizStatusSync`（**不是**每次 `complete`）。`finishTaskProcess` 会清掉行上的 `instanceId`，所以把**方法入参** `processInstanceId` 传给 `notifyInitiator`：

```java
@Autowired
private MessageSender messageSender;

public void onApproved(String processInstanceId) {
    if (finishScrap(processInstanceId, true)) {
        return;
    }
    WfTaskProcess process = finishTaskProcess(processInstanceId, APPROVED_PASS);
    if (process == null) {
        return;
    }
    if (WfProcessServiceImpl.TYPE_TASK.equals(process.getType())) {
        wfTaskProcessMapper.updateTaskStatus(process.getExtraId(), ProjectTaskStatusEnum.DOING.getStatus());
    } else if (WfProcessServiceImpl.TYPE_PROJECT.equals(process.getType())) {
        wfTaskProcessMapper.upateProjectStatus(process.getExtraId(), ProjectStatusEnum.DOING.getStatus());
    }
    notifyInitiator(process, processInstanceId, true);
}

public void onRejected(String processInstanceId) {
    if (finishScrap(processInstanceId, false)) {
        return;
    }
    WfTaskProcess process = finishTaskProcess(processInstanceId, APPROVED_REJECT);
    if (process != null && WfProcessServiceImpl.TYPE_TASK.equals(process.getType())) {
        wfTaskProcessMapper.updateTaskStatus(process.getExtraId(), ProjectTaskStatusEnum.NO_STARTED.getStatus());
    }
    if (process != null) {
        notifyInitiator(process, processInstanceId, false);
    }
}

private void notifyInitiator(WfTaskProcess process, String processInstanceId, boolean passed) {
    if (process == null || !StringUtils.hasText(process.getCreatedBy())) {
        return;
    }
    Long uid;
    try {
        uid = Long.parseLong(process.getCreatedBy());
    } catch (NumberFormatException e) {
        log.warn("审批消息跳过：createdBy 不是 userId, value={}", process.getCreatedBy());
        return;
    }
    String biz = passed ? SiteMessage.BIZ_APPROVE_PASS : SiteMessage.BIZ_APPROVE_REJECT;
    String title = passed ? "审批通过" : "审批驳回";
    String content = title + "，业务类型=" + process.getType() + "，业务id=" + process.getExtraId();
    String bizId = StringUtils.hasText(processInstanceId) ? processInstanceId : process.getExtraId();
    messageSender.send(uid, title, content, biz, bizId);
}
```

物料报废 `finishScrap` 返回 true 时本 Sprint 不发站内信。

---

## U3 企微（密文回调 + 可选推送占位）

### 3.1 WxCpProperties

```java
@Data
@Component
@ConfigurationProperties(prefix = "wx.cp")
public class WxCpProperties {
    private boolean enabled = false;
    private String corpId;
    private Integer agentId;
    private String secret;
    private String token;
    /** EncodingAESKey，长度必须 43 */
    private String aesKey;
}
```

### 3.2 WxMessageSender

```java
@Service
@Primary
@ConditionalOnProperty(prefix = "wx.cp", name = "enabled", havingValue = "true")
@Slf4j
public class WxMessageSender implements MessageSender {
    @Autowired
    private DbMessageSender dbMessageSender;
    @Autowired
    private WxCpProperties wxCpProperties;

    @Override
    public void send(Long userId, String title, String content, String bizType, String bizId) {
        dbMessageSender.send(userId, title, content, bizType, bizId);
        try {
            String text = title + "\n" + (content == null ? "" : content);
            log.info("企微推送(占位) agentId={}, corpId={}, userId={}, text={}",
                    wxCpProperties.getAgentId(), wxCpProperties.getCorpId(), userId, text);
        } catch (Exception e) {
            log.warn("企微推送失败（已落库）: {}", e.getMessage());
        }
    }
}
```

`enabled=false` 时本 Bean 不创建，注入的是 `DbMessageSender`。

### 3.3 加解密（对照 pmhub `WXBizMsgCrypt`）

**验签必须是 4 个数**：`token, timestamp, nonce, echostr|Encrypt` 字典序拼接后 SHA1。

**解密**：`aesKey = Base64.decode(encodingAesKey + "=")`（32 字节），IV = aesKey 前 16 字节，AES/CBC/NoPadding；PKCS#7 去垫后结构为  
`16 随机 + 4 网络序长度 + 明文 + corpId`，尾部 corpId 必须等于配置。

包内类（完整源码见仓库，此处与实装一致）：

- `exception/AesException.java`
- `utils/wx/SHA1.java`（package-private）
- `utils/wx/PKCS7Encoder.java`（package-private）
- `utils/wx/WxBizMsgCrypt.java`（public）

`WxBizMsgCrypt` 核心：

```java
public class WxBizMsgCrypt {
    private final byte[] aesKey;
    private final String token;
    private final String receiveId;

    public WxBizMsgCrypt(String token, String encodingAesKey, String receiveId) throws AesException {
        if (encodingAesKey == null || encodingAesKey.length() != 43) {
            throw new AesException(AesException.IllegalAesKey);
        }
        this.token = token;
        this.receiveId = receiveId;
        this.aesKey = Base64.getDecoder().decode(encodingAesKey + "=");
    }

    public String verifyUrl(String msgSignature, String timeStamp, String nonce, String echoStr)
            throws AesException {
        String signature = SHA1.getSHA1(token, timeStamp, nonce, echoStr);
        if (!signature.equals(msgSignature)) {
            throw new AesException(AesException.ValidateSignatureError);
        }
        return decrypt(echoStr);
    }

    public String decryptMsg(String msgSignature, String timeStamp, String nonce, String encrypt)
            throws AesException {
        String signature = SHA1.getSHA1(token, timeStamp, nonce, encrypt);
        if (!signature.equals(msgSignature)) {
            throw new AesException(AesException.ValidateSignatureError);
        }
        return decrypt(encrypt);
    }

    private String decrypt(String text) throws AesException {
        // AES/CBC/NoPadding → PKCS7 decode → 拆 random/len/msg/corpId → 校验 receiveId
        // （完整实现见仓库 WxBizMsgCrypt.java）
        ...
    }
}
```

单测：`taskforge-oa/.../WxBizMsgCryptTest`（自造密文 → `verifyUrl`）。

### 3.4 WxCallbackController（纯文本，不包 `R`）

```java
@RestController
@RequestMapping("/oa/wx/callback")
@Slf4j
public class WxCallbackController {

    private static final Pattern ENCRYPT_XML = Pattern.compile("<Encrypt><!\\[CDATA\\[(.+?)]]></Encrypt>");
    private static final Pattern ENCRYPT_PLAIN = Pattern.compile("<Encrypt>([^<]+)</Encrypt>");

    @Autowired
    private WxCpProperties wxCpProperties;

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public String checkUrl(@RequestParam("msg_signature") String msgSignature,
            @RequestParam("timestamp") String timestamp,
            @RequestParam("nonce") String nonce,
            @RequestParam("echostr") String echoStr) {
        try {
            WxBizMsgCrypt crypt = buildCrypt();
            String plain = crypt.verifyUrl(msgSignature, timestamp, nonce, echoStr);
            log.info("企微回调 URL 验证通过");
            return plain;   // 明文，Content-Type: text/plain
        } catch (AesException e) {
            log.warn("企微回调 URL 验证失败: {}", e.getMessage());
            return e.getMessage();  // 不要 500
        } catch (Exception e) {
            log.error("企微回调 URL 验证异常", e);
            return "error";
        }
    }

    @PostMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public String callback(@RequestParam("msg_signature") String msgSignature,
            @RequestParam("timestamp") String timestamp,
            @RequestParam("nonce") String nonce,
            @RequestParam(value = "Encrypt", required = false) String encryptParam,
            @RequestBody(required = false) String body) {
        try {
            String encrypt = StringUtils.hasText(encryptParam) ? encryptParam : extractEncrypt(body);
            if (!StringUtils.hasText(encrypt)) {
                log.warn("企微回调 POST 无 Encrypt，跳过解密; bodyLen={}",
                        body == null ? 0 : body.length());
                return "";
            }
            WxBizMsgCrypt crypt = buildCrypt();
            String plain = crypt.decryptMsg(msgSignature, timestamp, nonce, encrypt);
            log.info("企微回调 POST 验签通过, plainLen={}", plain == null ? 0 : plain.length());
            return "";  // 本 Sprint 只打日志
        } catch (AesException e) {
            log.warn("企微回调 POST 验签/解密失败: {}", e.getMessage());
            return "";
        } catch (Exception e) {
            log.error("企微回调 POST 异常", e);
            return "";
        }
    }

    private WxBizMsgCrypt buildCrypt() throws AesException {
        return new WxBizMsgCrypt(
                wxCpProperties.getToken(),
                wxCpProperties.getAesKey(),
                wxCpProperties.getCorpId());
    }

    private static String extractEncrypt(String body) { /* CDATA 或普通 Encrypt 标签 */ }
}
```

企微后台回调 URL：`https://公网域名/oa/wx/callback`。

### 验证 U3

- `WxBizMsgCryptTest` 通过  
- 企微「保存」回调 URL 时 GET 验证成功  
- `enabled=false` 时业务发信仍只落库、不报错  

---

## U4 OAuth2（学习 + 实现指南，代码尚未落地）

> **先分清两件事**（很多人会混）：  
> - **企微 OAuth / SSO**（U3 相关）：用户从**企业微信**跳进 TaskForge，TaskForge 是**客户端**。  
> - **U4 OAuth2**：TaskForge 自己当**授权服务器**，让**别的系统**（第三方客户端）用「授权码」拿到本系统用户身份。  
> 本节只讲后者。不依赖企业微信；本地用 Postman / 一个假回调页就能联调。

### 它解决什么问题

场景：公司另有一个「报表门户 / 看板 / 外挂工具」，不想再做一套账号密码，希望用户点「用 TaskForge 登录」后，能拿到该用户的基础资料。

标准做法就是 **OAuth2 授权码模式（Authorization Code）**：

```text
第三方客户端                     TaskForge（授权服务器）              用户浏览器
     |                                    |                              |
     |  1. 302 → /oauth2/authorize?client_id&redirect_uri&state          |
     |----------------------------------→|←—— 用户须已登录 TaskForge ——→|
     |                                    |  2. 是否已同意该 client？      |
     |                                    |     否 → 授权页 → POST agree  |
     |                                    |     是 → 生成一次性 code       |
     |  3. 302 → redirect_uri?code=&state= |                              |
     |←-----------------------------------|                              |
     |  4. POST /oauth2/token (code + client_secret)                     |
     |----------------------------------→|  校验 secret、消费 code       |
     |  5. { access_token }               |                              |
     |←-----------------------------------|                              |
     |  6. GET /oauth2/user  Authorization: Bearer …                     |
     |----------------------------------→|  用 token 查用户资料           |
```

要点：

| 概念                            | 含义                                             |
| ----------------------------- | ---------------------------------------------- |
| `client_id` / `client_secret` | 事先登记的第三方应用身份；secret **只在服务端换 token 时用**，不要进浏览器 |
| `code`                        | 一次性、短命授权码（Redis）；换完即删                          |
| `access_token`                | 第三方后续调资源接口的凭证                                  |
| `agree` 表                     | 「这个用户曾经同意过这个 client」，避免每次都弹授权页                 |
| `redirect_uri`                | code 只能打回登记过的地址，防劫持                            |

### 对照 pmhub（只读）

| 能力 | pmhub 路径 / 类 | 说明 |
|------|-----------------|------|
| 授权 | `GET /sso/oauth2/authorize` → `SysLoginController.oauth2Authorize` | 已登录 + 已 agree → 返回带 code 的 redirectUrl；否则返回前端授权页路径 `/authorize?...` |
| 同意 | `POST /sso/oauth2/agree` | 写 `pmhub_oauth2_agree` |
| 换票 | `POST /sso/oauth2/accessToken` | 校验 `client_secret`，`code`→Redis UUID token（**不是**若依 JWT） |
| 用户资料 | `GET /sso/oauth2/user` | Header `Authorization: Bearer {token}` |
| 客户端信息 | `GET /sso/oauth2/client?client_id=` | 返回名称/图标，**去掉 secret** |
| Service | `OAuth2ServiceImpl` | Redis：`auth2_code:` 1 分钟；`auth2_token:` 15 分钟 |
| Security | `accessToken`、`user` **permitAll**；`authorize`/`agree` 要登录 | |

pmhub 表（你库里已有，来自 `sql/pmhub_20240305.sql`）：

- `pmhub_oauth2_client`：`client_id` / `client_secret` / `client_name` / `img`（**无** `redirect_uri` 列）
- `pmhub_oauth2_agree`：`user_id` + `client_id`

### TaskForge 简化约定（相对 pmhub）

本 Sprint **故意砍掉**完整 CAS/OIDC，只做能讲清流程的最小闭环：

| 项              | TaskForge U4                                                                   | pmhub                                |
| -------------- | ------------------------------------------------------------------------------ | ------------------------------------ |
| 路径前缀           | `/oauth2/*`（不必抄 `/sso/oauth2`）                                                 | `/sso/oauth2/*`                      |
| code 有效期       | **5 分钟**                                                                       | 1 分钟                                 |
| 换票产物           | 优先走现有 **`TokenService.createToken(LoginUser)`**（与登录 JWT 同源，第三方拿了就能调本系统需登录 API） | 独立 Redis UUID，只能调 `/sso/oauth2/user` |
| `redirect_uri` | 表上 **加列**，authorize 时必须与登记值一致                                                  | 请求参数带，未落库校验                          |
| 刷新令牌 / 第三方自动开户 | **不做**                                                                         | 也没有标准 refresh                        |
| 前端授权页          | 可后置；联调可用固定「已同意」测试数据跳过                                                          | 有 `/authorize` 页                     |

若你希望 **100% 对齐 pmhub**（独立 OAuth token + `/user`），也可以；下面骨架按「计划默认：换本系统 JWT」写，分支处标了备选。

### 文件落点

| 动作 | 路径 |
|------|------|
| DDL | `sql/sprint-u-oauth2.sql`：`ALTER pmhub_oauth2_client ADD redirect_uri ...`；可插一条测试 client |
| 实体 | `taskforge-system/.../domain/OAuth2Client.java`、`OAuth2Agree.java`（`@TableName` 仍用 `pmhub_oauth2_*`） |
| Mapper | `OAuth2ClientMapper`、`OAuth2AgreeMapper` extends `BaseMapper` |
| Service | `IOAuth2Service` + `OAuth2ServiceImpl` |
| Controller | `taskforge-admin/.../controller/system/OAuth2Controller.java`（或挂在 LoginController，建议独立类） |
| Security | `SecurityConfig`：`/oauth2/token`（及若做 `/oauth2/user`）`permitAll`；`/oauth2/authorize`、`/oauth2/agree` **要登录** |

### Redis Key

```text
oauth2:code:{code}   → userId（Long），TTL 5 分钟，换票后 delete
```

### 模块边界（为什么 Service 不调 TokenService）

`taskforge-system` **不能**依赖 `taskforge-framework`。因此：

- `IOAuth2Service`：只管 client / agree / code（Redis）
- `OAuth2Controller`（admin）：校验通过后，用 `UserDetailsService.loadUserByUsername` 组 `LoginUser`，再 `TokenService.createToken`

---

### 4.1 DDL — `sql/sprint-u-oauth2.sql`

```sql
-- Sprint U4：OAuth2 客户端补 redirect_uri + 联调用 demo 客户端
-- 表 pmhub_oauth2_client / pmhub_oauth2_agree 已在 pmhub_20240305.sql

ALTER TABLE pmhub_oauth2_client
    ADD COLUMN redirect_uri varchar(512) NULL COMMENT '授权回调地址（精确匹配）' AFTER img;

-- 联调专用；上线前改掉 secret / 删掉本行
INSERT INTO pmhub_oauth2_client (id, client_name, client_id, client_secret, img, redirect_uri)
VALUES (
    REPLACE(UUID(), '-', ''),
    'Demo Client',
    'demo',
    'demo-secret',
    NULL,
    'http://127.0.0.1:5500/callback.html'
);
```

---

### 4.2 实体

`taskforge-system/.../domain/OAuth2Client.java`

```java
package com.zhq.taskforge.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("pmhub_oauth2_client")
public class OAuth2Client {

    @TableId
    private String id;

    private String clientName;

    private String clientId;

    private String clientSecret;

    private String img;

    /** 授权回调，authorize 时必须精确等于请求里的 redirect_uri */
    private String redirectUri;
}
```

`taskforge-system/.../domain/OAuth2Agree.java`

```java
package com.zhq.taskforge.system.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

@Data
@TableName("pmhub_oauth2_agree")
public class OAuth2Agree {

    @TableId
    private String id;

    private Long userId;

    private String clientId;
}
```

请求体（可放 domain 或 controller 内静态类）：

```java
package com.zhq.taskforge.system.domain.bo;

import lombok.Data;

@Data
public class OAuth2AgreeBo {
    private String clientId;
}

@Data
public class OAuth2TokenBo {
    private String clientId;
    private String clientSecret;
    private String code;
    /** 固定 authorization_code，可校验 */
    private String grantType;
}
```

> MyBatis-Plus 默认驼峰：`client_id` ↔ `clientId`。若你全局关了 map-underscore-to-camel，再加 `@TableField("client_id")`。

---

### 4.3 Mapper

```java
package com.zhq.taskforge.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.system.domain.OAuth2Client;

public interface OAuth2ClientMapper extends BaseMapper<OAuth2Client> {
}
```

```java
package com.zhq.taskforge.system.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.system.domain.OAuth2Agree;

public interface OAuth2AgreeMapper extends BaseMapper<OAuth2Agree> {
}
```

---

### 4.4 Service 接口

`taskforge-system/.../service/IOAuth2Service.java`

```java
package com.zhq.taskforge.system.service;

import com.zhq.taskforge.system.domain.OAuth2Client;

public interface IOAuth2Service {

    boolean isAgree(Long userId, String clientId);

    void agree(Long userId, String clientId);

    /** 查库；找不到返回 null。对外展示前务必清掉 secret */
    OAuth2Client getClient(String clientId);

    boolean checkClientSecret(String clientId, String clientSecret);

    /** 写入 Redis，5 分钟；返回 code */
    String createCode(Long userId);

    /**
     * 读取并删除 code。
     * @return userId；无效/过期返回 null
     */
    Long consumeCode(String code);
}
```

---

### 4.5 Service 实现（完整）

`taskforge-system/.../service/impl/OAuth2ServiceImpl.java`

```java
package com.zhq.taskforge.system.service.impl;

import cn.hutool.core.util.IdUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.core.redis.RedisCache;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.system.domain.OAuth2Agree;
import com.zhq.taskforge.system.domain.OAuth2Client;
import com.zhq.taskforge.system.mapper.OAuth2AgreeMapper;
import com.zhq.taskforge.system.mapper.OAuth2ClientMapper;
import com.zhq.taskforge.system.service.IOAuth2Service;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

@Service
public class OAuth2ServiceImpl implements IOAuth2Service {

    private static final String CODE_KEY = "oauth2:code:";
    private static final int CODE_TTL_MINUTES = 5;

    @Autowired
    private OAuth2AgreeMapper oauth2AgreeMapper;

    @Autowired
    private OAuth2ClientMapper oauth2ClientMapper;

    @Autowired
    private RedisCache redisCache;

    @Override
    public boolean isAgree(Long userId, String clientId) {
        if (userId == null || StrUtil.isBlank(clientId)) {
            return false;
        }
        Long count = oauth2AgreeMapper.selectCount(new LambdaQueryWrapper<OAuth2Agree>()
                .eq(OAuth2Agree::getUserId, userId)
                .eq(OAuth2Agree::getClientId, clientId));
        return count != null && count > 0;
    }

    @Override
    public void agree(Long userId, String clientId) {
        if (userId == null || StrUtil.isBlank(clientId)) {
            throw new ServiceException("clientId 不能为空");
        }
        if (getClient(clientId) == null) {
            throw new ServiceException("客户端不存在");
        }
        if (isAgree(userId, clientId)) {
            return;
        }
        OAuth2Agree row = new OAuth2Agree();
        row.setId(IdUtil.fastSimpleUUID());
        row.setUserId(userId);
        row.setClientId(clientId);
        oauth2AgreeMapper.insert(row);
    }

    @Override
    public OAuth2Client getClient(String clientId) {
        if (StrUtil.isBlank(clientId)) {
            return null;
        }
        return oauth2ClientMapper.selectOne(new LambdaQueryWrapper<OAuth2Client>()
                .eq(OAuth2Client::getClientId, clientId));
    }

    @Override
    public boolean checkClientSecret(String clientId, String clientSecret) {
        OAuth2Client client = getClient(clientId);
        if (client == null || StrUtil.isBlank(clientSecret)) {
            return false;
        }
        return clientSecret.equals(client.getClientSecret());
    }

    @Override
    public String createCode(Long userId) {
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }
        String code = IdUtil.fastSimpleUUID();
        redisCache.setCacheObject(CODE_KEY + code, userId, CODE_TTL_MINUTES, TimeUnit.MINUTES);
        return code;
    }

    @Override
    public Long consumeCode(String code) {
        if (StrUtil.isBlank(code)) {
            return null;
        }
        String key = CODE_KEY + code;
        Long userId = redisCache.getCacheObject(key);
        redisCache.deleteCacheObject(key);
        return userId;
    }
}
```

---

### 4.6 Controller（完整）

`taskforge-admin/.../controller/system/OAuth2Controller.java`

```java
package com.zhq.taskforge.web.controller.system;

import cn.hutool.core.util.StrUtil;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.core.domain.entity.SysUser;
import com.zhq.taskforge.common.core.domain.model.LoginUser;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.framework.web.service.TokenService;
import com.zhq.taskforge.system.domain.OAuth2Agree;
import com.zhq.taskforge.system.domain.OAuth2Client;
import com.zhq.taskforge.system.domain.bo.OAuth2TokenBo;
import com.zhq.taskforge.system.service.IOAuth2Service;
import com.zhq.taskforge.system.service.ISysUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/oauth2")
@Tag(name = "OAuth2 授权服务器")
public class OAuth2Controller {

    @Autowired
    private IOAuth2Service oauth2Service;

    @Autowired
    private ISysUserService userService;

    @Autowired
    private UserDetailsService userDetailsService;

    @Autowired
    private TokenService tokenService;

    /**
     * 授权端点（需登录）。
     * 未同意：返回 needAgree=true，前端再调 /oauth2/agree。
     * 已同意：返回 redirectUrl = redirect_uri?code=...&state=...
     */
    @GetMapping("/authorize")
    @Operation(summary = "OAuth2 授权码")
    public R<Map<String, Object>> authorize(
            @RequestParam("client_id") String clientId,
            @RequestParam("redirect_uri") String redirectUri,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "response_type", required = false, defaultValue = "code") String responseType) {

        if (!"code".equals(responseType)) {
            throw new ServiceException("仅支持 response_type=code");
        }
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }

        OAuth2Client client = oauth2Service.getClient(clientId);
        if (client == null) {
            throw new ServiceException("客户端不存在");
        }
        if (StrUtil.isBlank(client.getRedirectUri())
                || !client.getRedirectUri().equals(redirectUri)) {
            throw new ServiceException("redirect_uri 不匹配");
        }

        Map<String, Object> data = new HashMap<>();
        data.put("clientId", client.getClientId());
        data.put("clientName", client.getClientName());

        if (!oauth2Service.isAgree(userId, clientId)) {
            data.put("needAgree", true);
            return R.ok(data);
        }

        String code = oauth2Service.createCode(userId);
        StringBuilder redirect = new StringBuilder(client.getRedirectUri())
                .append(client.getRedirectUri().contains("?") ? "&" : "?")
                .append("code=").append(code);
        if (StrUtil.isNotBlank(state)) {
            redirect.append("&state=").append(state);
        }
        data.put("needAgree", false);
        data.put("code", code);
        data.put("redirectUrl", redirect.toString());
        return R.ok(data);
    }

    /** 用户同意授权（需登录） */
    @PostMapping("/agree")
    @Operation(summary = "同意 OAuth2 客户端")
    public R<Void> agree(@RequestBody OAuth2Agree body) {
        Long userId = SecurityUtils.getUserId();
        if (userId == null) {
            throw new ServiceException("用户未登录");
        }
        oauth2Service.agree(userId, body.getClientId());
        return R.ok();
    }

    /**
     * 令牌端点（匿名 + client_secret）。
     * 消费 code → 组装 LoginUser → 本系统 JWT。
     */
    @PostMapping("/token")
    @Operation(summary = "授权码换 access_token")
    public R<Map<String, Object>> token(@RequestBody OAuth2TokenBo body) {
        if (body == null
                || StrUtil.hasBlank(body.getClientId(), body.getClientSecret(), body.getCode())) {
            throw new ServiceException("client_id / client_secret / code 不能为空");
        }
        if (StrUtil.isNotBlank(body.getGrantType())
                && !"authorization_code".equals(body.getGrantType())) {
            throw new ServiceException("仅支持 grant_type=authorization_code");
        }
        if (!oauth2Service.checkClientSecret(body.getClientId(), body.getClientSecret())) {
            throw new ServiceException("客户端密钥错误");
        }

        Long userId = oauth2Service.consumeCode(body.getCode());
        if (userId == null) {
            throw new ServiceException("授权码无效或已过期");
        }

        SysUser user = userService.selectUserById(userId);
        if (user == null) {
            throw new ServiceException("用户不存在");
        }
        // 与账号密码登录同一套权限装填
        LoginUser loginUser = (LoginUser) userDetailsService.loadUserByUsername(user.getUserName());
        String accessToken = tokenService.createToken(loginUser);

        Map<String, Object> data = new HashMap<>();
        data.put("access_token", accessToken);
        data.put("token_type", "bearer");
        return R.ok(data);
    }

    /** 客户端公开信息（可匿名；不返回 secret） */
    @GetMapping("/client")
    @Operation(summary = "客户端信息")
    public R<OAuth2Client> client(@RequestParam("client_id") String clientId) {
        OAuth2Client client = oauth2Service.getClient(clientId);
        if (client == null) {
            throw new ServiceException("客户端不存在");
        }
        client.setClientSecret(null);
        return R.ok(client);
    }
}
```

`OAuth2TokenBo`（若上面拆成独立文件）：

```java
package com.zhq.taskforge.system.domain.bo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class OAuth2TokenBo {

    @JsonProperty("client_id")
    private String clientId;

    @JsonProperty("client_secret")
    private String clientSecret;

    private String code;

    @JsonProperty("grant_type")
    private String grantType;
}
```

> `agree` 用实体 `OAuth2Agree` 只取 `clientId` 即可；若前端传 `client_id`，给字段加 `@JsonProperty("client_id")`。

---

### 4.7 SecurityConfig 改动

在现有 `permitAll` 列表中增加 `/oauth2/token`、`/oauth2/client`（authorize / agree **不要**放行）：

```java
.authorizeHttpRequests(auth -> auth.requestMatchers(
        "/doc.html", "/login", "/register",
        "/v3/api-docs/**", "/swagger-ui/**", "/webjars/**",
        "/favicon.ico", "/captchaImage",
        "/profile/**",
        "/public/link/open",
        "/oa/wx/callback",
        "/oauth2/token",
        "/oauth2/client").permitAll()
        .anyRequest().authenticated())
```

---

### 4.8 联调用假回调页（可选）

`callback.html` 放到任意静态服务（Live Server 5500）：

```html
<!DOCTYPE html>
<html>
<head><meta charset="utf-8"><title>OAuth2 Callback</title></head>
<body>
  <h1>callback</h1>
  <pre id="out"></pre>
  <script>
    document.getElementById('out').textContent = location.search;
  </script>
</body>
</html>
```

---

### 本地联调步骤

1. 执行 `sql/sprint-u-oauth2.sql`。  
2. 浏览器登录 TaskForge，复制 `Authorization: Bearer …`。  
3. 带登录态：  
   `GET /oauth2/authorize?client_id=demo&redirect_uri=http://127.0.0.1:5500/callback.html&state=xyz`  
4. 若 `needAgree=true`：`POST /oauth2/agree` body `{"clientId":"demo"}`，再 authorize。  
5. 用返回的 `code`：  
   `POST /oauth2/token`  
   ```json
   {
     "client_id": "demo",
     "client_secret": "demo-secret",
     "code": "<上一步的 code>",
     "grant_type": "authorization_code"
   }
   ```  
6. 用 `access_token` 调 `GET /getInfo`，应是授权用户。  
7. **同一 code 再换一次应失败**；改错 secret 应失败；未登录调 authorize 应 401。

### 安全注意

- `redirect_uri` **精确匹配**（不要 `startsWith`）  
- `client_secret` 永不返回前端；`/oauth2/client` 里置 null  
- code 一次性；TTL 靠 Redis  
- `/oauth2/token` 匿名但必须 secret  
- demo secret 勿推公开仓  

### 验收 U4

- [ ] 表有 `redirect_uri`；demo client 可插入  
- [ ] 已登录 + 已 agree → authorize 得到 code / redirectUrl  
- [ ] token 用 code+secret 换到可用 access_token；同一 code 再换失败  
- [ ] secret 错误失败；未登录 authorize 被拦  
- [ ] agree 后第二次 authorize 不再 `needAgree`

实现落地后，把本节标题改成「与仓库一致」，并勾掉计划里的 U4 验收项。

---

## 前端对照（F17）

| 动作 | 方法 | 路径 |
|------|------|------|
| 我的消息 | GET | `/oa/message/my` |
| 标已读 | PUT | `/oa/message/read` body=`["id",...]` |

`bizType`：`task_assign` / `task_overdue` → 任务；`approve_pass` / `approve_reject` → 已办/待办。

---

## 验收

- [x] U0–U1 站内信 API  
- [x] U2 指派 / 逾期 / 审批挂点  
- [x] U3 密文回调 + `WxMessageSender` 开关  
- [ ] U4 OAuth2  
- [ ] 前端 Sprint 17 铃铛  

写完 U0–U3 建议本地联调后提交一版；提交前注意 `application-dev.yml` 中的企微密钥。
