# Sprint W 完整代码指南（Outbox + RocketMQ）

> 配套计划：[23-sprint-w-async-mq.md](./23-sprint-w-async-mq.md)  
> 前端对齐：[../frontend/19-sprint-async-admin.md](../frontend/19-sprint-async-admin.md)  
> 用法：按 **W0 → W1 → W2 → W3 → W4** 顺序敲；F19 可后做。  
> 对照只读：`E:\pmhub-boot` 的 `RocketMqUtils` / `OAMessageConsumer`（常注释掉；用的是 **rocketmq-client-java 5.x** Proxy API）。  
> 本指南用更贴近 Kafka 心智的 **经典 `rocketmq-client`：`DefaultMQProducer` / `DefaultMQPushConsumer`**，本机 Docker Broker 即可，不必上 Proxy。  
> **不做**：多 Broker、事务消息两阶段、用 MQ 替换 WebSocket。  
> **投递策略（已定）**：**afterCommit 立刻异步发 MQ**（快路径）+ 定时只捞 **超过 30s 仍 PENDING**（兜底）。不要只靠定时全量扫。  
> **MQ 部署**：本机 Docker **或** 自有服务器/云主机均可；App 只改 `taskforge.rocketmq.name-server`，代码不用分两套。  
> **服务器手把手**：[23-sprint-w-rocketmq-server.md](./23-sprint-w-rocketmq-server.md)

---

## 先看清楚的几件事（写之前必读）

| 现状 | 影响 | 本指南处理 |
|------|------|------------|
| U 的业务直接调 `MessageSender` → 同步落库 | 接口与发信同线程 | **`QueueMessageSender` `@Primary`**：只写 Outbox |
| 若只定时扫 PENDING | 固定多秒延迟，体验差 | **主流**：`afterCommit` 异步 `trySend`；Job 只扫超时漏网 |
| `WxMessageSender` 也是 `@Primary`（wx 开时） | 会和入队抢 Primary | W 之后：**去掉 Wx 的 MessageSender Primary** |
| `DbMessageSender` 实现了 `MessageSender` | Consumer 再注入接口 → **死循环** | Consumer **只注入 `DbMessageSender` 具体类** |
| pmhub `pmhub_async` 是离线任务表 | 字段对不上消息投递 | **新建** `tf_message_outbox` |
| Kafka offset / 消费者组 | RocketMQ 也有 Group | 配置里写清 `producer.group` / `consumer.group` |
| token 密钥类配置 | 勿进 git | NameServer 写 `application-local.yml` |

```powershell
# 本机 Docker 示例；若 MQ 已在服务器上，跳过 compose，只配 name-server
docker compose -f docker/rocketmq/docker-compose.yml up -d
mvn clean install -DskipTests
mvn -pl taskforge-admin spring-boot:run "-Dspring-boot.run.profiles=dev"
```

服务器部署注意：

1. Broker 的 `brokerIP1` 必须是 **应用机器能访问到的 IP**（别写成只有容器内网通的地址）。  
2. Windows 开发机连远程 MQ：`application-local.yml` 里 `name-server: 192.168.x.x:9876`（或你的公网/内网地址）。  
3. 上云前先在服务器 `mqadmin` / 控制台建好 Topic（如 `TF_SITE_MESSAGE`）。  
4. 生产建议 MQ 与 App **同内网**，不要把 9876/10911 无必要地暴露公网。

最终文件清单（✚ 新建，✎ 修改）：

```text
docker/rocketmq/
  ✚ docker-compose.yml
  ✚ broker.conf                    # 可选：brokerIP1=宿主机可达地址

sql/
  ✚ sprint-w-message-outbox.sql
  ✚ sprint-w-async-menu.sql        # 可选 F19

taskforge-oa/pom.xml               # ✎ rocketmq-client
taskforge-oa/.../
  ✚ domain/MessageOutbox.java
  ✚ domain/dto/SiteMessagePayload.java
  ✚ mapper/MessageOutboxMapper.java
  ✚ mapper/MessageOutboxMapper.xml # 或注解 SQL
  ✚ config/RocketMqProperties.java
  ✚ config/RocketMqConfig.java
  ✚ mq/RocketMqProducer.java
  ✚ mq/OutboxDispatcher.java            # 共用 trySend（快路径 + 兜底 + retry）
  ✚ mq/OutboxRelayJob.java              # 只扫 PENDING 且超过 30s
  ✚ mq/SiteMessageConsumer.java
  ✚ service/IMessageOutboxService.java
  ✚ service/impl/MessageOutboxServiceImpl.java
  ✚ service/impl/QueueMessageSender.java  # insert + afterCommit
  ✎ service/impl/DbMessageSender.java   # 注释：仅 Direct 投递
  ✎ service/impl/WxMessageSender.java   # 去掉 @Primary；或改为投递钩子

taskforge-admin/.../
  ✚ controller/tool/AsyncController.java
  ✎ application-dev.yml                 # rocketmq.enabled 等占位
  ✎ application-local.yml.example       # name-server 示例

父 POM（可选）dependencyManagement 锁版本
```

状态机：

```text
0 PENDING ──afterCommit / 兜底 Job / retry 的 trySend──► 1 SENT ──Consumer──► 2 DONE
    │                                                      │
    └──── 发送失败 / 次数满 ─────────────────────────────► 3 FAILED
              ▲
              └── PUT /retry → PENDING 后再异步 trySend
```

---

## W0 环境 + 依赖 + 建表

### 0.1 Docker Compose（示例）

路径建议：`TaskForge/docker/rocketmq/docker-compose.yml`。

> 镜像名/端口以你本机能拉到的为准；下面是常见 **4.9.x / 5.x apache/rocketmq** 思路。若拉取失败，换成你已会的镜像，只要最终有 **NameServer `9876`**、Broker 注册成功即可。

```yaml
# docker/rocketmq/docker-compose.yml
services:
  namesrv:
    image: apache/rocketmq:5.1.4
    container_name: tf-rmq-namesrv
    ports:
      - "9876:9876"
    command: sh mqnamesrv
    environment:
      JAVA_OPT_EXT: "-Xms256m -Xmx256m"

  broker:
    image: apache/rocketmq:5.1.4
    container_name: tf-rmq-broker
    ports:
      - "10911:10911"
      - "10909:10909"
    environment:
      NAMESRV_ADDR: "namesrv:9876"
      JAVA_OPT_EXT: "-Xms512m -Xmx512m"
    depends_on:
      - namesrv
    # Windows / Docker Desktop：务必让 broker 对外宣告的 IP 是宿主机能连的
    # 可挂 broker.conf：brokerIP1=host.docker.internal 或你的局域网 IP
    command: sh mqbroker -n namesrv:9876 -c /home/rocketmq/rocketmq-5.1.4/conf/broker.conf
```

创建 Topic（容器里执行，名称与配置一致）：

```bash
docker exec -it tf-rmq-broker sh mqadmin updateTopic -n namesrv:9876 -t TF_SITE_MESSAGE -c DefaultCluster
```

### 0.2 Maven

父 POM（可选）或直接 `taskforge-oa/pom.xml`：

```xml
<dependency>
    <groupId>org.apache.rocketmq</groupId>
    <artifactId>rocketmq-client</artifactId>
    <version>5.1.4</version>
</dependency>
```

> 与 pmhub 的 `rocketmq-client-java`（5.x gRPC/Proxy）**不是同一个包**。本指南走经典 TCP 客户端，和 Kafka Client 更像。

### 0.3 SQL

```sql
-- sql/sprint-w-message-outbox.sql
CREATE TABLE IF NOT EXISTS tf_message_outbox (
  id            varchar(64)  NOT NULL COMMENT 'UUID',
  topic         varchar(128) NOT NULL,
  tag           varchar(64)  DEFAULT NULL,
  body          text         NOT NULL COMMENT 'JSON payload',
  status        tinyint      NOT NULL DEFAULT 0 COMMENT '0PENDING 1SENT 2DONE 3FAILED',
  retry_count   int          NOT NULL DEFAULT 0,
  error_msg     varchar(1024) DEFAULT NULL,
  mq_msg_id     varchar(128) DEFAULT NULL,
  created_time  datetime     NOT NULL,
  updated_time  datetime     NOT NULL,
  PRIMARY KEY (id),
  KEY idx_status_created (status, created_time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='站内消息 Outbox';
```

### 0.4 配置

`application-dev.yml`（占位）：

```yaml
taskforge:
  rocketmq:
    enabled: false          # local 打开
    name-server: 127.0.0.1:9876
    producer-group: tf_site_producer
    consumer-group: tf_site_consumer
    topic: TF_SITE_MESSAGE
    tag: site_message
    relay-batch-size: 20
    max-retry: 3
```

`application-local.yml.example` 追加：

```yaml
taskforge:
  rocketmq:
    enabled: true
    name-server: 127.0.0.1:9876
```

### 0.5 属性类

```java
// taskforge-oa/.../config/RocketMqProperties.java
package com.zhq.taskforge.oa.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

@Data
@Component
@ConfigurationProperties(prefix = "taskforge.rocketmq")
public class RocketMqProperties {
    /** false 时不创建 Producer/Consumer，Relay 空跑；入队仍可写表 */
    private boolean enabled = false;
    private String nameServer = "127.0.0.1:9876";
    private String producerGroup = "tf_site_producer";
    private String consumerGroup = "tf_site_consumer";
    private String topic = "TF_SITE_MESSAGE";
    private String tag = "site_message";
    private int relayBatchSize = 20;
    private int maxRetry = 3;
    /** 兜底：PENDING 超过该秒数才被 Job 捞起（默认 30） */
    private int staleSeconds = 30;
}
```

`application-dev.yml` 可加：

```yaml
taskforge:
  rocketmq:
    stale-seconds: 30
    relay-delay-ms: 15000   # Job 多久跑一次；与 stale 无关，只决定兜底延迟上限
```

### 验证 W0

- `docker ps` 看到 namesrv/broker  
- 表已建  
- 项目能 `mvn -pl taskforge-oa compile`（先加依赖）

---

## W1 Outbox 入队（改 MessageSender）

### 1.1 Payload

```java
// domain/dto/SiteMessagePayload.java
package com.zhq.taskforge.oa.domain.dto;

import lombok.Data;

@Data
public class SiteMessagePayload {
    /** 关联 outbox 主键，消费后标 DONE、幂等用 */
    private String outboxId;
    private Long userId;
    private String title;
    private String content;
    private String bizType;
    private String bizId;
}
```

### 1.2 实体

```java
// domain/MessageOutbox.java
package com.zhq.taskforge.oa.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

@Data
@TableName("tf_message_outbox")
public class MessageOutbox {

    public static final int PENDING = 0;
    public static final int SENT = 1;
    public static final int DONE = 2;
    public static final int FAILED = 3;

    @TableId(type = IdType.INPUT)
    private String id;
    private String topic;
    private String tag;
    private String body;
    private Integer status;
    private Integer retryCount;
    private String errorMsg;
    private String mqMsgId;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;
}
```

### 1.3 Mapper

```java
package com.zhq.taskforge.oa.mapper;

import java.util.List;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhq.taskforge.oa.domain.MessageOutbox;

public interface MessageOutboxMapper extends BaseMapper<MessageOutbox> {

    /** 兜底专用：超时仍 PENDING 的漏网行（不要用来做快路径） */
    @Select("""
            SELECT * FROM tf_message_outbox
            WHERE status = 0
              AND created_time <= DATE_SUB(NOW(), INTERVAL #{staleSeconds} SECOND)
            ORDER BY created_time ASC
            LIMIT #{limit}
            """)
    List<MessageOutbox> selectStalePending(@Param("staleSeconds") int staleSeconds,
                                          @Param("limit") int limit);

    /** 乐观抢占：只有仍是期望状态才更新 */
    @Update("""
            UPDATE tf_message_outbox
            SET status = #{newStatus}, mq_msg_id = #{mqMsgId},
                error_msg = #{errorMsg}, retry_count = #{retryCount},
                updated_time = NOW()
            WHERE id = #{id} AND status = #{expectStatus}
            """)
    int casUpdate(@Param("id") String id,
                  @Param("expectStatus") int expectStatus,
                  @Param("newStatus") int newStatus,
                  @Param("mqMsgId") String mqMsgId,
                  @Param("errorMsg") String errorMsg,
                  @Param("retryCount") int retryCount);
}
```

### 1.4 Service（列表 / 重放也会用）

```java
package com.zhq.taskforge.oa.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.oa.domain.MessageOutbox;

public interface IMessageOutboxService {
    void enqueue(MessageOutbox row);
    Page<MessageOutbox> page(long pageNum, long pageSize, Integer status);
    void resetToPending(String id);
    void markDone(String id);
    void markFailed(String id, String error, int retryCount);
}
```

实现里 `enqueue` = `insert`；`resetToPending` 校验当前为 FAILED 再改 PENDING、retry=0、清空 error。  
`【学员填写】` 可用 LambdaQueryWrapper 分页。

### 1.5 QueueMessageSender（insert + afterCommit）

```java
package com.zhq.taskforge.oa.service.impl;

import java.time.LocalDateTime;
import java.util.concurrent.Executor;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.alibaba.fastjson2.JSON;
import com.zhq.taskforge.oa.config.RocketMqProperties;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.domain.dto.SiteMessagePayload;
import com.zhq.taskforge.oa.mq.OutboxDispatcher;
import com.zhq.taskforge.oa.service.IMessageOutboxService;
import com.zhq.taskforge.oa.service.MessageSender;

import cn.hutool.core.util.IdUtil;
import lombok.extern.slf4j.Slf4j;

/**
 * 业务唯一入口：写 Outbox；事务提交后再异步 trySend（快路径）。
 * mq.enabled=false 时只入队，不调度发送。
 */
@Service
@Primary
@Slf4j
public class QueueMessageSender implements MessageSender {

    @Autowired
    private IMessageOutboxService outboxService;
    @Autowired
    private RocketMqProperties mqProperties;
    @Autowired(required = false)
    private OutboxDispatcher outboxDispatcher;
    /** 可用 Spring 默认或自建 ThreadPoolTaskExecutor；没有就用 Runnable::run 仅作兜底（会占 afterCommit 线程） */
    @Autowired(required = false)
    @Qualifier("outboxExecutor")
    private Executor outboxExecutor;

    @Override
    public void send(Long userId, String title, String content, String bizType, String bizId) {
        String id = IdUtil.fastSimpleUUID();
        SiteMessagePayload payload = new SiteMessagePayload();
        payload.setOutboxId(id);
        payload.setUserId(userId);
        payload.setTitle(title);
        payload.setContent(content);
        payload.setBizType(bizType);
        payload.setBizId(bizId);

        MessageOutbox row = new MessageOutbox();
        row.setId(id);
        row.setTopic(mqProperties.getTopic());
        row.setTag(mqProperties.getTag());
        row.setBody(JSON.toJSONString(payload));
        row.setStatus(MessageOutbox.PENDING);
        row.setRetryCount(0);
        row.setCreatedTime(LocalDateTime.now());
        row.setUpdatedTime(row.getCreatedTime());
        outboxService.enqueue(row);
        log.debug("outbox 入队 id={}, userId={}, bizType={}", id, userId, bizType);

        scheduleSendAfterCommit(id);
    }

    private void scheduleSendAfterCommit(String outboxId) {
        if (outboxDispatcher == null || !mqProperties.isEnabled()) {
            return;
        }
        Runnable task = () -> {
            try {
                outboxDispatcher.trySend(outboxId);
            } catch (Exception e) {
                log.warn("afterCommit trySend 失败，等兜底 Job id={}: {}", outboxId, e.toString());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    runAsync(task);
                }
            });
        } else {
            // 无事务：仍异步发，避免堵业务线程
            runAsync(task);
        }
    }

    private void runAsync(Runnable task) {
        if (outboxExecutor != null) {
            outboxExecutor.execute(task);
        } else {
            // 【学员填写】建议配一个 outboxExecutor Bean；临时可 new Thread(task).start()
            new Thread(task, "outbox-send").start();
        }
    }
}
```

可选线程池（`RocketMqConfig` 或单独配置类）：

```java
@Bean(name = "outboxExecutor")
public Executor outboxExecutor() {
    var exec = new org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor();
    exec.setCorePoolSize(2);
    exec.setMaxPoolSize(8);
    exec.setQueueCapacity(1000);
    exec.setThreadNamePrefix("outbox-");
    exec.initialize();
    return exec;
}
```

### 1.6 调整 Db / Wx，避免死循环

**`DbMessageSender`**：保留 `@Service`，**不要** `@Primary`；注释：`仅供 Consumer / 直发测试注入本类`。

**`WxMessageSender`**：删掉 `@Primary`（或不再 implements `MessageSender`）。

`pushTest` → 入队 + afterCommit 快路径；MQ/Consumer 正常时很快进收件箱（不是干等定时器）。

### 验证 W1

1. `enabled=false`：只入队，不发 MQ。  
2. `enabled=true`：指派 / `pushTest` 后表先 PENDING，**通常很快变 SENT**（不依赖 30s Job）。  
3. 断点确认走的是 `QueueMessageSender`。

---

## W2 Producer + Dispatcher + 超时兜底 Job

### 2.1 RocketMqConfig + Producer

```java
package com.zhq.taskforge.oa.config;

import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@ConditionalOnProperty(prefix = "taskforge.rocketmq", name = "enabled", havingValue = "true")
public class RocketMqConfig {

    @Bean(initMethod = "start", destroyMethod = "shutdown")
    public DefaultMQProducer defaultMQProducer(RocketMqProperties props) {
        DefaultMQProducer producer = new DefaultMQProducer(props.getProducerGroup());
        producer.setNamesrvAddr(props.getNameServer());
        // 【学员填写】可按需 setSendMsgTimeout / setRetryTimesWhenSendFailed
        return producer;
    }
}
```

```java
package com.zhq.taskforge.oa.mq;

import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.zhq.taskforge.oa.config.RocketMqProperties;

import lombok.extern.slf4j.Slf4j;

@Component
@ConditionalOnProperty(prefix = "taskforge.rocketmq", name = "enabled", havingValue = "true")
@Slf4j
public class RocketMqProducer {

    @Autowired
    private DefaultMQProducer producer;
    @Autowired
    private RocketMqProperties props;

    /** @param keys 建议 outboxId（类似 Kafka key） */
    public String send(String keys, String bodyJson) throws Exception {
        Message msg = new Message(
                props.getTopic(),
                props.getTag(),
                keys,
                bodyJson.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        SendResult result = producer.send(msg);
        log.info("MQ 已发送 keys={}, msgId={}, status={}", keys, result.getMsgId(), result.getSendStatus());
        return result.getMsgId();
    }
}
```

### 2.2 OutboxDispatcher（快路径 / 兜底 / retry 共用）

```java
package com.zhq.taskforge.oa.mq;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.zhq.taskforge.oa.config.RocketMqProperties;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.mapper.MessageOutboxMapper;

import lombok.extern.slf4j.Slf4j;

@Component
@ConditionalOnProperty(prefix = "taskforge.rocketmq", name = "enabled", havingValue = "true")
@Slf4j
public class OutboxDispatcher {

    @Autowired
    private MessageOutboxMapper outboxMapper;
    @Autowired
    private RocketMqProducer rocketMqProducer;
    @Autowired
    private RocketMqProperties props;

    /**
     * 将一条 PENDING 发到 Broker。CAS 保证 afterCommit 与 Job 不会双发成功两次业务语义
     * （后到的 CAS 会因 expectStatus 不匹配而跳过）。
     */
    public void trySend(String outboxId) {
        MessageOutbox row = outboxMapper.selectById(outboxId);
        if (row == null || !Integer.valueOf(MessageOutbox.PENDING).equals(row.getStatus())) {
            return;
        }
        try {
            String msgId = rocketMqProducer.send(row.getId(), row.getBody());
            int n = outboxMapper.casUpdate(
                    row.getId(), MessageOutbox.PENDING, MessageOutbox.SENT,
                    msgId, null, row.getRetryCount() == null ? 0 : row.getRetryCount());
            if (n == 0) {
                log.debug("outbox 已被其它路径发送 id={}", outboxId);
            }
        } catch (Exception e) {
            int retry = (row.getRetryCount() == null ? 0 : row.getRetryCount()) + 1;
            int newStatus = retry >= props.getMaxRetry()
                    ? MessageOutbox.FAILED : MessageOutbox.PENDING;
            String err = e.getMessage();
            if (err != null && err.length() > 1000) {
                err = err.substring(0, 1000);
            }
            outboxMapper.casUpdate(
                    row.getId(), MessageOutbox.PENDING, newStatus, null, err, retry);
            log.warn("trySend 失败 id={}, retry={}: {}", outboxId, retry, e.toString());
        }
    }
}
```

### 2.3 OutboxRelayJob（只捞漏网之鱼）

需 `@EnableScheduling`。

```java
package com.zhq.taskforge.oa.mq;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.zhq.taskforge.oa.config.RocketMqProperties;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.mapper.MessageOutboxMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * 兜底：只处理「创建超过 staleSeconds 仍 PENDING」。
 * 正常消息应已被 afterCommit 发出，不应依赖本 Job 才能送达。
 */
@Component
@ConditionalOnProperty(prefix = "taskforge.rocketmq", name = "enabled", havingValue = "true")
@Slf4j
public class OutboxRelayJob {

    @Autowired
    private MessageOutboxMapper outboxMapper;
    @Autowired
    private OutboxDispatcher outboxDispatcher;
    @Autowired
    private RocketMqProperties props;

    @Scheduled(fixedDelayString = "${taskforge.rocketmq.relay-delay-ms:15000}")
    public void relayStale() {
        List<MessageOutbox> batch = outboxMapper.selectStalePending(
                props.getStaleSeconds(), props.getRelayBatchSize());
        if (batch.isEmpty()) {
            return;
        }
        log.info("兜底扫描到 {} 条超时 PENDING", batch.size());
        for (MessageOutbox row : batch) {
            outboxDispatcher.trySend(row.getId());
        }
    }
}
```

> FAILED 再投递：W4 `retry` → PENDING 后 **立刻异步 trySend**，Job 仍兜底。  
> **不要**让 Job 扫描全部 PENDING，否则刚插入、还在 afterCommit 路上的行会和快路径抢发（虽有 CAS，但浪费且日志吵）。

### 验证 W2

- MQ 正常：入队后 **远小于 30s** 即 `SENT`（证明走的是 afterCommit，不是干等 Job）  
- 人为让首次 trySend 失败 / 进程在提交后崩溃：超过 `staleSeconds` 后 Job 能发出  
- Broker 持续不可用：retry 满 → `FAILED`，业务接口仍 200  

---

## W3 Consumer → DbMessageSender

```java
package com.zhq.taskforge.oa.mq;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.apache.rocketmq.client.consumer.DefaultMQPushConsumer;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyContext;
import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.client.consumer.listener.MessageListenerConcurrently;
import org.apache.rocketmq.common.message.MessageExt;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.alibaba.fastjson2.JSON;
import com.zhq.taskforge.oa.config.RocketMqProperties;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.domain.dto.SiteMessagePayload;
import com.zhq.taskforge.oa.mapper.MessageOutboxMapper;
import com.zhq.taskforge.oa.service.IMessageOutboxService;
import com.zhq.taskforge.oa.service.impl.DbMessageSender;

import lombok.extern.slf4j.Slf4j;

/**
 * 注意：注入 DbMessageSender 具体类，禁止注入 MessageSender（会进 Queue 死循环）。
 */
@Component
@ConditionalOnProperty(prefix = "taskforge.rocketmq", name = "enabled", havingValue = "true")
@Slf4j
public class SiteMessageConsumer implements InitializingBean, DisposableBean {

    @Autowired
    private RocketMqProperties props;
    @Autowired
    private DbMessageSender dbMessageSender;
    @Autowired
    private IMessageOutboxService outboxService;
    @Autowired
    private MessageOutboxMapper outboxMapper;

    private DefaultMQPushConsumer consumer;

    @Override
    public void afterPropertiesSet() throws Exception {
        consumer = new DefaultMQPushConsumer(props.getConsumerGroup());
        consumer.setNamesrvAddr(props.getNameServer());
        consumer.subscribe(props.getTopic(), props.getTag());
        consumer.registerMessageListener((MessageListenerConcurrently) this::onMessages);
        consumer.start();
        log.info("SiteMessageConsumer 已启动 group={}, topic={}",
                props.getConsumerGroup(), props.getTopic());
    }

    private ConsumeConcurrentlyStatus onMessages(List<MessageExt> msgs,
                                                 ConsumeConcurrentlyContext ctx) {
        for (MessageExt msg : msgs) {
            String json = new String(msg.getBody(), StandardCharsets.UTF_8);
            try {
                SiteMessagePayload p = JSON.parseObject(json, SiteMessagePayload.class);
                if (p == null || p.getOutboxId() == null) {
                    log.warn("非法消息，跳过: {}", json);
                    continue;
                }
                MessageOutbox row = outboxMapper.selectById(p.getOutboxId());
                if (row != null && Integer.valueOf(MessageOutbox.DONE).equals(row.getStatus())) {
                    // 幂等：已完成直接 ACK
                    continue;
                }
                dbMessageSender.send(
                        p.getUserId(), p.getTitle(), p.getContent(),
                        p.getBizType(), p.getBizId());
                outboxService.markDone(p.getOutboxId());
            } catch (Exception e) {
                log.error("消费失败 msgId={}: {}", msg.getMsgId(), e.toString());
                // 【学员填写】可把对应 outbox 标 FAILED / retry+1
                // 返回 RECONSUME_LATER 让 MQ 有限重试；毒消息靠 max reconsume 或手动 FAILED
                return ConsumeConcurrentlyStatus.RECONSUME_LATER;
            }
        }
        return ConsumeConcurrentlyStatus.CONSUME_SUCCESS;
    }

    @Override
    public void destroy() {
        if (consumer != null) {
            consumer.shutdown();
        }
    }
}
```

`markDone` 建议：

```java
outboxMapper.casUpdate(id, MessageOutbox.SENT, MessageOutbox.DONE, null, null, /*keep*/ retry);
// 若存在 SENT→DONE 竞态，也可允许 expectStatus in (SENT, PENDING) —— 学习阶段 SENT 即可
```

### 验证 W3

1. `pushTest` → 数秒内收件箱有「WebSocket 测试」，outbox=`DONE`。  
2. 登录用户连着 WS 应收到推送（V）。  
3. 停 Consumer、只开 Relay：停在 `SENT`；再开 Consumer → `DONE`。

---

## W4 管理 API

```java
package com.zhq.taskforge.web.controller.tool;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.service.IMessageOutboxService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "异步消息 Outbox")
@RestController
@RequestMapping("/tool/async")
public class AsyncController {

    @Autowired
    private IMessageOutboxService outboxService;

    @GetMapping("/list")
    @Operation(summary = "Outbox 分页（非 RocketMQ 控制台）")
    @PreAuthorize("hasAnyAuthority('tool:async:list', '*:*:*')")
    public R<Page<MessageOutbox>> list(
            @RequestParam(defaultValue = "1") Long pageNum,
            @RequestParam(defaultValue = "10") Long pageSize,
            @RequestParam(required = false) Integer status) {
        return R.ok(outboxService.page(pageNum, pageSize, status));
    }

    /**
     * 改回 PENDING 后异步 trySend（与 afterCommit 同路径）；Job 仍兜底。
     */
    @PutMapping("/retry/{id}")
    @Operation(summary = "失败重放：PENDING + 异步 trySend")
    @PreAuthorize("hasAnyAuthority('tool:async:retry', '*:*:*')")
    public R<Void> retry(@PathVariable String id) {
        outboxService.resetToPending(id);
        // 【学员填写】注入 OutboxDispatcher（required=false）+ Executor，异步 trySend(id)
        return R.ok();
    }
}
```

权限字可进 `PermissionConstants`，菜单 SQL 给 F19 用。

> 超管若没有字面量 `*:*:*`，可与 V 的 `pushTest` 一样用 `SecurityUtils.isAdmin` 兜底，或保证菜单权给到 admin。

### 验证 W4

- 列表按 `status=3` 能看到失败行  
- `retry` 后变 `0`，并很快再次 `SENT`→`DONE`（异步 trySend，不必干等 30s）  

---

## F19 前端要点（摘要）

见 [../frontend/19-sprint-async-admin.md](../frontend/19-sprint-async-admin.md)。

```js
// api/tool/async.js
export function listAsync(query) {
  return request.get('/tool/async/list', { params: query })
}
export function retryAsync(id) {
  return request.put(`/tool/async/retry/${id}`)
}
```

默认筛 FAILED；重放文案：**「已重新入队并触发投递」**（仍可能经兜底 Job）。

---

## 和 Kafka / pmhub 的差异（复盘）

| 点 | Kafka 习惯 | 本 Sprint | pmhub |
|----|------------|-----------|-------|
| 可靠投递 | Outbox + afterCommit | Outbox + afterCommit + 超时扫 | 多直接 `RocketMqUtils.push`，async 表另作离线任务 |
| Client | KafkaProducer | `DefaultMQProducer` | `rocketmq-client-java` Producer（Proxy） |
| 过滤 | header / 多 topic | **Tag** | Tag=`WX_MASSAGE` |
| 业务发送 | 常异步 | `QueueMessageSender` | OA Consumer 里推企微 |

---

## 验收清单

- [ ] Docker NameServer/Broker 可达；配置在 local，不进 git  
- [ ] 业务只入队；收件箱只在消费后出现  
- [ ] 正常路径：**不靠 30s Job** 也能 PENDING→SENT→DONE  
- [ ] 超时 PENDING 能被兜底 Job 发出；失败可到 FAILED 且可 retry  
- [ ] Consumer **未**注入 `MessageSender` 接口  
- [ ] `WxMessageSender` 不再抢 `@Primary`  
- [ ] （可选）F19 列表 + 重放  

写完 W3 建议用 `pushTest` + 两个浏览器账号把 V 的实时通知再冒烟一遍。
