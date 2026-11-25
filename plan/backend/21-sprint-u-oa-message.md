# Sprint U：消息与企微 / OAuth2

> **状态**：● U0–U4 已实现并联调（2026-11-25）；前端见 [17](../frontend/17-sprint-message.md)  
> **估算**：站内消息 3～4 人日；企微实连 + OAuth2 再加 5～8 人日  
> **目标**：对齐 pmhub-oa 的产品能力：任务指派/逾期/待办提醒，审批结果通知；可选企微回调与 OAuth2 客户端。  
> **前置**：I 逾期 Job、H/P 审批、Q 任务认领。  
> **库表**：`pmhub_project_task_notify`、`pmhub_task_message_deal`、`pmhub_oauth2_*`。  
> **不做**：抄全套企微模板卡片 DTO；RocketMQ 集群（发送口先同步或内存队列，W 再换 MQ）。

## 文件对照

| 看 pmhub | TaskForge |
|----------|-----------|
| `pmhub-project/.../domain/ProjectTaskNotify.java`、`job/TaskNotifyJob.java` | 若 M 已建则 **改** `TaskNotifyJob`，让它调用消息接口；M 没做就本 Sprint **新建** 这两个 |
| `pmhub-workflow/.../domain/WfTaskMessageDeal.java`、`mapper/WfTaskMessageDealMapper.java` | **新建** `taskforge-workflow/.../domain/WfTaskMessageDeal.java` + Mapper（消息处理记录） |
| `pmhub-oa/.../oa/consumer/OAMessageConsumer.java` | **新建模块** `taskforge-oa/`，里面 **新建** `.../service/MessageSender.java`（接口）和 `DbMessageSender.java`（只落库）。先不要抄 consumer 里的 MQ |
| `pmhub-oa/.../domain/workWx/dto/body/notice/TaskAssignRemindDTO.java`、`TaskOverdueRemindDTO.java`、`TodoRemindDTO.java` | 只作字段参考。站内消息用一个 `SiteMessage` 即可，**不必**按 DTO 一个类一个类建 |
| `pmhub-admin/.../oa/workWx/CallbackController.java` | 做 U3 时 **新建** `taskforge-admin/.../controller/oa/WxCallbackController.java` |
| `pmhub-system/.../service/impl/OAuth2ServiceImpl.java` 及 `domain/PmhubOAuth2*.java` | 做 U4 时 **新建** `taskforge-system/.../domain/OAuth2Client.java`、`OAuth2Agree.java`、`service/impl/OAuth2ServiceImpl.java`、`taskforge-admin` 里一个 `OAuth2Controller` |

父 POM 与 admin 依赖加上 `taskforge-oa`。

---

## 0. 过程

没有企业微信时，做到 U2 就停。U3、U4 分开排。

### U1 站内消息

1. 看 `pmhub_project_task_notify` 或 `pmhub_task_message_deal` 哪张更像「收件箱」。选字段能表达接收人、标题、已读、业务 id 的那张，建 `SiteMessage` 实体。两张都别扭就用 `pmhub_task_message_deal`，缺列不要改生产表结构，把内容塞进已有文本列。
2. `MessageSender.send(userId, title, content, bizType, bizId)` 只 insert。
3. `GET /oa/message/my`：当前用户，未读在前。
4. `PUT /oa/message/read`：body 为 id 列表，只能改自己的。

### U2 接到现有业务

1. 任务 add 里如果指定了执行人且不是创建人，`send` 一条，bizType=`task_assign`。
2. `TaskOverdueJob` 把任务改成逾期之后，给执行人 `send`，bizType=`task_overdue`。审批中被跳过的任务不要发。
3. `WfTaskServiceImpl.complete` 成功后给发起人 `send`，bizType=`approve_pass`。reject 同理 `approve_reject`。
4. 这三处都不直接写 Mapper，只调 `MessageSender`。

### U3 企微（可选）

1. 配置项：`wx.cp.enabled`、corpId、secret、agentId、token、aesKey。enabled 不是 true 时，`WxMessageSender` 不创建，只剩落库。
2. 新建 `WxMessageSender`：先落库（调 U1），enabled 时本 Sprint 只打占位日志（模板卡片 / 真实 HTTP 后补）。
3. 回调 `/oa/wx/callback` 必须走**安全密文模式**（对照 pmhub `WXBizMsgCrypt`）：  
   - GET：`SHA1(sort(token,timestamp,nonce,echostr))` 验签 → AES 解密 echostr → 校验 corpId → **纯文本**返回明文（不要包 `R`）。  
   - POST：抽 body 里 `Encrypt`，先验签再解密，本 Sprint 只打日志。  
   - 验签失败返回错误串，不要 500。完整代码见 [21-sprint-u-code-guide.md](./21-sprint-u-code-guide.md)。

### U4 OAuth2（可选）

> **不是企微登录。** 是 TaskForge 当授权服务器，给第三方应用发授权码。完整流程与文件落点见 [21-sprint-u-code-guide.md §U4](./21-sprint-u-code-guide.md)。

1. 客户端表用已有 `pmhub_oauth2_client`，**ALTER 加 `redirect_uri`**；`pmhub_oauth2_agree` 记「用户已同意某 client」。
2. `GET /oauth2/authorize`（需登录）：校验 client + redirect_uri；未 agree 则先同意；已同意则生成一次性 code 放 Redis（5 分钟），带回调地址。
3. `POST /oauth2/agree`（需登录）：写入 agree 表。
4. `POST /oauth2/token`（匿名 + client_secret）：code 换本系统 JWT（`TokenService.createToken`）；code 用过即删。
5. Security：放行 `/oauth2/token`；authorize/agree 保持登录。
6. 不做刷新令牌，不做第三方用户自动开户；前端授权页可后置。

---

## 1. 模块

```text
taskforge-oa/          # 新建；MessageSender 接口
taskforge-admin/       # /oa/message/* 、/oa/wx/callback 、/oauth2/*
```

project / workflow 只依赖接口，不直接调企微 HTTP。

---

## 2. 验收

- [x] 指派任务产生一条站内消息，列表可已读  
- [x] 跑逾期 Job 后，执行人有逾期消息（审批中任务仍跳过改状态）  
- [x] 开关关闭时不发企微、不报错（`WxMessageSender` ConditionalOnProperty）  
- [x] 企微回调密文验签 GET/POST（`WxBizMsgCrypt`）  
- [x] U4：demo 客户端授权码换本系统 JWT，二次 code 失效，JWT 可调 `/getInfo`

---

## 3. 排期切法

| 刀 | 人日 | 依赖外部环境 |
|----|------|----------------|
| U1–U2 站内 | 3～4 | 无 |
| U3 企微 | 3～5 | 企业微信应用 |
| U4 OAuth2 | 2～3 | 无 |
