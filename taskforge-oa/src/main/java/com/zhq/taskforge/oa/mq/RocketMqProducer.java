package com.zhq.taskforge.oa.mq;

import java.nio.charset.StandardCharsets;

import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.client.producer.SendStatus;
import org.apache.rocketmq.common.message.Message;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import com.zhq.taskforge.oa.config.RocketMqProperties;

import lombok.extern.slf4j.Slf4j;

/**
 * RocketMQ 同步发送薄封装
 */
@Component
@ConditionalOnProperty(prefix = "taskforge.rocketmq", name = "enabled", havingValue = "true")
@Slf4j
public class RocketMqProducer {

    @Autowired
    private DefaultMQProducer producer;

    @Autowired
    private RocketMqProperties props;

    /**
     * 发送站内消息事件到 RocketMQ。
     *
     * @param keys     建议使用 outboxId，便于在 MQ 侧按业务键检索轨迹
     * @param bodyJson SiteMessagePayload 序列化后的 JSON
     * @return Broker 签收返回的 msgId
     */
    public String send(String keys, String bodyJson) throws Exception {
        Message msg = new Message(
                props.getTopic(),
                props.getTag(),
                keys,
                bodyJson.getBytes(StandardCharsets.UTF_8));
        SendResult result = producer.send(msg);
        if (result == null || result.getSendStatus() != SendStatus.SEND_OK) {
            String status = result == null ? "null" : String.valueOf(result.getSendStatus());
            throw new IllegalStateException("RocketMQ 发送未返回 SEND_OK, status=" + status);
        }
        log.info("MQ 已发送 keys={}, msgId={}, status={}", keys, result.getMsgId(), result.getSendStatus());
        return result.getMsgId();
    }
}
