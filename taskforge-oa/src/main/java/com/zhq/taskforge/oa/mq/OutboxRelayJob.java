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
 * 兜底巡逻任务：只捞「超过 staleSeconds 秒仍处于 PENDING」的漏网消息，
 * 避免与正常 afterCommit 快路径抢发。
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
        if (batch == null || batch.isEmpty()) {
            return;
        }
        log.info("Outbox 兜底扫描到 {} 条超时 PENDING 记录", batch.size());
        for (MessageOutbox row : batch) {
            outboxDispatcher.trySend(row.getId());
        }
    }
}
