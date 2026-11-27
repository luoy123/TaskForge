# Sprint W：异步消息（Outbox 表 + RocketMQ）

> **完整注释代码**：[23-sprint-w-code-guide.md](./23-sprint-w-code-guide.md)（W0→W4 + F19 摘要）  
> **自有服务器装 MQ**：[23-sprint-w-rocketmq-server.md](./23-sprint-w-rocketmq-server.md)

> **状态**：排队（已定为真 RocketMQ，不再用「仅扫表」兜底）  
> **估算**：4～6 人日（含本机 Docker 起 MQ）  
> **目标**：业务通知改为 **先落本地消息表（Outbox）→ 发 RocketMQ → Consumer 再调 MessageSender**；失败可查、可重放。顺带用 Kafka 经验对照学 MQ。  
> **前置**：U 的 `MessageSender` / 站内信；V 的 WebSocket 推送可保留在真正 `send` 时触发。  
> **对照**：pmhub OA 侧用 **RocketMQ**（`OAMessageConsumer` / `RocketMqUtils`，默认常注释掉）；`pmhub_async` 在 pmhub 里主要是「离线任务」表，**不是**标准消息 Outbox。本 Sprint **按生产常用的 Outbox + MQ** 设计，字段更贴近投递语义。

## 架构（必读）

**投递策略（主流版，已定）**：平时 **事务提交后（afterCommit）立刻异步发 MQ**（毫秒级）；定时任务 **只捞「超过 N 秒仍 PENDING」的漏网之鱼** 做兜底。不要做成「只靠每几秒全表扫 PENDING」——那会固定多秒延迟。

```text
业务（指派 / 逾期 / 审批）──同一本地事务──► insert outbox (PENDING)
    │
    │  TransactionSynchronization.afterCommit
    ▼
异步线程 OutboxDispatcher.trySend(id) ──► Producer ──► status=SENT + mqMsgId
    │
    │  （进程挂了 / afterCommit 没跑到 / 发送瞬断）
    ▼
OutboxRelayJob（定时）只扫：status=PENDING AND created_time < now-30s
    └── 同样走 OutboxDispatcher.trySend

RocketMQ Broker
    ▼
SiteMessageConsumer ──► DbMessageSender（收件箱 + WS）──► status=DONE
```

要点：

1. **业务线程只入队**（写表），接口在事务提交后即可返回；真正 `send` MQ 在 afterCommit 异步线程，不拖长请求。  
2. **表负责可查 / 可重放 / 兜底**；**MQ 负责解耦**；快路径靠 afterCommit。  
3. Consumer 里调现有落库逻辑；**不要**在 Consumer 里再入队，否则死循环。  
4. Relay 与 afterCommit **共用同一套 `trySend` + CAS**，避免双发靠 `status=PENDING→SENT` 抢占。  
5. 单机学习够用；**不做**多机 Exactly-Once 的完整方案（幂等用 outbox id）。

### Kafka → RocketMQ 对照（学习用）

| 你熟悉的 Kafka     | 本 Sprint RocketMQ                 | 说明                             |
| -------------- | --------------------------------- | ------------------------------ |
| Topic          | Topic                             | 都按主题路由                         |
| Partition      | Queue（队列）                         | 并行消费单位，概念接近                    |
| Consumer Group | Consumer Group                    | 同组内负载均衡                        |
| Producer       | DefaultMQProducer                 | 发消息                            |
| Consumer       | DefaultMQPushConsumer / Lite pull | 推模式更常见                         |
| key            | keys / 业务 id                      | 查轨迹、幂等                         |
| headers        | 用户属性 / Tag                        | Tag 做简单过滤                      |
| offset         | Consume offset                    | 由 Broker 侧管理为主                 |
| （无直接对应）        | Tag                               | 同一 Topic 下再过滤，如 `site_message` |
| 事务 / Outbox    | 本地表 + 发送                          | 可靠投递常用套路，两边一样                  |

MQ 环境（二选一即可）：

- **本机学习**：Docker Compose 起 NameServer + Broker。  
- **自有服务器 / 上云**（推荐你后面正式部署用）：在 Ubuntu 等机器上装 RocketMQ（Docker 或官方包均可），App 只配 `name-server: 主机:9876`。防火墙放行 **9876**（NameServer）以及 Broker 对外端口（常见 **10911**；若用 VIP/通道再按文档开）。  

连接信息一律放 `application-local.yml` 或服务器环境变量（已 gitignore），仓库只留 `application-local.yml.example`。**不要**把生产 NameServer 写进会提交的 `application-dev.yml`。

---

## 文件对照

| 看 / 参考 | TaskForge |
|-----------|-----------|
| pmhub `RocketMqUtils`、`OAMessageConsumer`（思路） | **新建** Producer / Consumer 封装；API 用官方 client，不必抄 pmhub 工具类一字不差 |
| pmhub `pmhub_async`（仅作「异步可查」灵感） | **新建表** `tf_message_outbox`（见下）；实体 + Mapper + Service |
| pmhub `AsyncController` | **新建** `taskforge-admin/.../controller/tool/AsyncController.java` |
| U 的 `MessageSender` / `DbMessageSender` | **改**：对外 `MessageSender` 改为入队；保留 `DbMessageSender` 给 Consumer 调（可改名 `DirectMessageSender` 或包内可见） |

建议包结构：

```text
taskforge-common 或 taskforge-oa
  mq/SiteMessagePayload.java          # JSON 体：userId,title,content,bizType,bizId
taskforge-oa
  domain/MessageOutbox.java
  mapper/MessageOutboxMapper.java
  service/MessageOutboxService.java
  service/impl/QueueMessageSender.java  # insert + afterCommit 触发 trySend
  mq/RocketMqProducer.java
  mq/OutboxDispatcher.java              # 共用：CAS + send（快路径与兜底都调它）
  mq/OutboxRelayJob.java                # 只扫「PENDING 且超过 30s」
  mq/SiteMessageConsumer.java           # 消费 → DbMessageSender
taskforge-admin
  controller/tool/AsyncController.java
sql/sprint-w-message-outbox.sql
sql/sprint-w-async-menu.sql             # 可选，给 F19
```

### 表 `tf_message_outbox`（新建）

| 列 | 说明 |
|----|------|
| `id` | varchar PK（UUID） |
| `topic` | 如 `TF_SITE_MESSAGE` |
| `tag` | 如 `site_message` |
| `body` | JSON 文本（payload） |
| `status` | `0` PENDING / `1` SENT（已进 Broker）/ `2` DONE（消费成功）/ `3` FAILED |
| `retry_count` | int，默认 0 |
| `error_msg` | 最近一次错误，可空 |
| `mq_msg_id` | Broker 返回的 msgId，可空 |
| `created_time` / `updated_time` | datetime |

> 若坚持复用库里已有 `pmhub_async`：字段语义对不上（那是离线任务进度表），**不推荐**硬塞；学习 Outbox 用专用表更清楚。

---

## 过程

### W0 环境与依赖

1. Docker 起 NameServer + Broker；控制台可选。  
2. 父 POM / `taskforge-oa`（或 `framework`）加 RocketMQ 客户端依赖（版本与 Boot3 / JDK17 兼容即可）。  
3. 配置：`rocketmq.name-server`、`rocketmq.producer.group`、`rocketmq.consumer.group`、topic 名；`enabled` 开关。`enabled=false` 时入队仍写表，但 Relay/Consumer 不启动（方便没 Docker 时编译）。  
4. 执行 `sql/sprint-w-message-outbox.sql`。

### W1 入队 + afterCommit 快路径

1. 新建 `QueueMessageSender`（`@Primary`）：`send(...)` 序列化 payload、`insert` outbox=`PENDING`。  
2. **若当前有事务**：`TransactionSynchronizationManager.registerSynchronization`，在 `afterCommit` 里 `executor.execute(() -> dispatcher.trySend(id))`。  
3. **若无事务**（少见）：insert 后直接异步 `trySend`（仍不要在业务线程同步堵 MQ）。  
4. 业务侧继续只调 `MessageSender`；**保留** `DbMessageSender` 给 Consumer。  
5. 验收：指派返回后通常 **1 秒内** 出现 SENT（MQ 正常时）；收件箱等 Consumer。

### W2 Producer + Dispatcher + 兜底 Job

1. `RocketMqProducer` 封装 `send(topic, tag, keys, body)`。  
2. `OutboxDispatcher.trySend(id)`：读行 → 非 PENDING 则 return → `producer.send` → CAS `PENDING→SENT`；失败则 `retry_count+1`，超限 → `FAILED`。  
3. `OutboxRelayJob`：**不要**扫全部 PENDING。只拉  
   `status=PENDING AND created_time <= now() - interval 30 second`（阈值可配，如每 15～30s 跑一次）。  
4. 验收：正常路径几乎不依赖 Job；故意在 afterCommit 前杀进程 / 让首次发送失败后，30s+ 后 Job 能把漏网行发出去。

### W3 Consumer

1. `SiteMessageConsumer` 订阅同一 topic/tag；解析 JSON → 调 `DbMessageSender.send(...)`。  
2. 成功：按业务键或 outbox id 把对应行标 `DONE`（payload 里带 `outboxId` 最省事）。  
3. 消费抛错：返回 reconsume / 记 FAILED；**最多有限次**，避免毒消息打爆。  
4. 幂等：同一 `outboxId` 已 DONE 则直接 ACK。  
5. 验收：收件箱出现消息；在线用户能收到 WebSocket（V）；outbox=`DONE`。

### W4 管理 API

1. `GET /tool/async/list`：分页，可按 status 筛。  
2. `PUT /tool/async/retry/{id}`：FAILED → PENDING、清 retry/error；然后 **异步调一次 `trySend`**（与 afterCommit 同路径）；Job 仍作兜底。  
3. 权限：管理员或 `tool:async:list` / `tool:async:retry`。  
4. 验收：手工造失败 → 列表可见 → 重放 → 再次成功。

### W5（可选）前端 F19

对齐 [../frontend/19-sprint-async-admin.md](../frontend/19-sprint-async-admin.md)。

---

## 验收清单

- [ ] Docker 下 NameServer/Broker 正常；配置走 local，不把地址密钥提交进仓库  
- [ ] 指派任务：接口立即返回；MQ 正常时 **很快** PENDING→SENT→DONE（不靠等定时器）  
- [ ] 关掉 Consumer：停在 SENT；打开后继续消费  
- [ ] 漏网场景：PENDING 超过 30s 后被 Job 发出  
- [ ] 消费故意抛错 / 发送失败：FAILED + retry；`retry` 后再次成功  
- [ ] 业务代码中无散落的 RocketMQ API（只在 mq 包 / Dispatcher / Consumer）

---

## 明确不做

- 集群多 Broker、事务消息完整两阶段、DLedger  
- 用 RocketMQ 替换 WebSocket  
- 把企微模板卡片整包抄进 Consumer（继续走现有 `WxMessageSender` 开关即可）  
- 必须上云 MQ；本机 Docker 即可  

---

## 说明

- 与旧版计划差异：取消「只扫表」；改为 **Outbox + RocketMQ**，投递用 **afterCommit 快路径 + 超时 PENDING 兜底**（不是纯定时全量扫）。  
- 完整注释代码指南：[23-sprint-w-code-guide.md](./23-sprint-w-code-guide.md)。  
- 这一刀是架构课；你已选定要真 MQ，故排进「正在做」即可。
