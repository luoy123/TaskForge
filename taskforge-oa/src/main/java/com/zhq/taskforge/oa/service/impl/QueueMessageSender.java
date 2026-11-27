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
 * 业务唯一消息入口（@Primary）：只写 Outbox 表，事务提交后异步投递 RocketMQ（快路径）。
 * 当 taskforge.rocketmq.enabled=false 时仅入队落表，不触发 MQ 发送。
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
                log.warn("afterCommit trySend 失败，交由兜底 Job 处理 id={}: {}", outboxId, e.toString());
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
            // 无事务时仍异步发，避免阻塞当前业务线程
            runAsync(task);
        }
    }

    private void runAsync(Runnable task) {
        if (outboxExecutor != null) {
            outboxExecutor.execute(task);
        } else {
            new Thread(task, "outbox-send").start();
        }
    }
}
