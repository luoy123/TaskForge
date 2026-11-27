package com.zhq.taskforge.oa.mq;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.zhq.taskforge.oa.config.RocketMqProperties;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.mapper.MessageOutboxMapper;

import lombok.extern.slf4j.Slf4j;

/**
 * Outbox 统一投递器：afterCommit 快路径、兜底定时 Job、管理员重放三路共用。
 */
@Component
@ConditionalOnProperty(prefix = "taskforge.rocketmq", name = "enabled", havingValue = "true")
@Slf4j
public class OutboxDispatcher {

    private static final int MAX_ERROR_LEN = 1000;

    @Autowired
    private MessageOutboxMapper outboxMapper;

    @Autowired
    private RocketMqProducer rocketMqProducer;

    @Autowired
    private RocketMqProperties props;

    /**
     * 尝试将一条 PENDING 记录发送到 RocketMQ，并用 CAS 将状态推进为 SENT；
     * 发送失败则递增 retryCount，达到上限落 FAILED。
     */
    public void trySend(String outboxId) {
        MessageOutbox row = outboxMapper.selectById(outboxId);
        if (row == null || !Integer.valueOf(MessageOutbox.PENDING).equals(row.getStatus())) {
            return;
        }
        int currentRetry = row.getRetryCount() == null ? 0 : row.getRetryCount();
        try {
            String msgId = rocketMqProducer.send(row.getId(), row.getBody());
            int n = outboxMapper.casUpdate(
                    row.getId(),
                    MessageOutbox.PENDING,
                    MessageOutbox.SENT,
                    msgId,
                    null,
                    currentRetry);
            if (n == 0) {
                log.debug("outbox 状态已被其它路径推进 id={}", outboxId);
            }
        } catch (Exception e) {
            int nextRetry = currentRetry + 1;
            int newStatus = nextRetry >= props.getMaxRetry()
                    ? MessageOutbox.FAILED
                    : MessageOutbox.PENDING;
            String err = e.getMessage() != null ? e.getMessage() : e.toString();
            if (err.length() > MAX_ERROR_LEN) {
                err = err.substring(0, MAX_ERROR_LEN);
            }
            outboxMapper.casUpdate(
                    row.getId(),
                    MessageOutbox.PENDING,
                    newStatus,
                    null,
                    err,
                    nextRetry);
            log.warn("trySend 失败 id={}, retry={}/{}, status={}: {}",
                    outboxId, nextRetry, props.getMaxRetry(), newStatus, e.toString());
        }
    }
}
