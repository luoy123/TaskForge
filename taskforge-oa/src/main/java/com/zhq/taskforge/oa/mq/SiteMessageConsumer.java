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
import com.zhq.taskforge.oa.service.impl.WxMessageSender;

import lombok.extern.slf4j.Slf4j;

/**
 * 站内信 RocketMQ 消费者。
 * 注意：必须注入 DbMessageSender 具体类，严禁注入 MessageSender 接口（否则会再次进 QueueMessageSender 死循环）。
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

    @Autowired(required = false)
    private WxMessageSender wxMessageSender;

    private DefaultMQPushConsumer consumer;

    @Override
    public void afterPropertiesSet() throws Exception {
        consumer = new DefaultMQPushConsumer(props.getConsumerGroup());
        consumer.setNamesrvAddr(props.getNameServer());
        consumer.subscribe(props.getTopic(), props.getTag());
        consumer.registerMessageListener((MessageListenerConcurrently) this::onMessages);
        consumer.start();
        log.info("SiteMessageConsumer 已启动 group={}, topic={}, tag={}",
                props.getConsumerGroup(), props.getTopic(), props.getTag());
    }

    ConsumeConcurrentlyStatus onMessages(List<MessageExt> msgs, ConsumeConcurrentlyContext ctx) {
        for (MessageExt msg : msgs) {
            String json = new String(msg.getBody(), StandardCharsets.UTF_8);
            SiteMessagePayload p = null;
            try {
                p = JSON.parseObject(json, SiteMessagePayload.class);
                if (p == null || p.getOutboxId() == null) {
                    log.warn("非法站内信消息，跳过 msgId={}, body={}", msg.getMsgId(), json);
                    continue;
                }
                MessageOutbox row = outboxMapper.selectById(p.getOutboxId());
                if (row != null && Integer.valueOf(MessageOutbox.DONE).equals(row.getStatus())) {
                    log.debug("幂等跳过已 DONE 消息 outboxId={}", p.getOutboxId());
                    continue;
                }
                dbMessageSender.send(
                        p.getUserId(), p.getTitle(), p.getContent(),
                        p.getBizType(), p.getBizId());
                if (wxMessageSender != null) {
                    wxMessageSender.pushWeCom(p.getUserId(), p.getTitle(), p.getContent());
                }
                outboxService.markDone(p.getOutboxId());
            } catch (Exception e) {
                int attempt = msg.getReconsumeTimes() + 1;
                String err = e.getMessage() != null ? e.getMessage() : e.toString();
                log.error("消费站内信失败 msgId={}, attempt={}/{}: {}",
                        msg.getMsgId(), attempt, props.getMaxRetry(), e.toString());
                if (p != null && p.getOutboxId() != null) {
                    if (attempt >= props.getMaxRetry()) {
                        // 达到最大消费重试次数：落 FAILED 交由管理员在 W4 页面排查重放，同时 ACK 避免毒消息持续刷屏
                        outboxService.markFailed(p.getOutboxId(), err, attempt);
                        continue;
                    }
                    outboxService.recordConsumeRetry(p.getOutboxId(), err, attempt);
                } else if (attempt >= props.getMaxRetry()) {
                    continue;
                }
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
