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
    /** 兜底 Job 间隔毫秒数 */
    private long relayDelayMs = 15000L;
    /** 发送超时毫秒数（跨地区云端服务器建议 >= 5000） */
    private int sendMsgTimeout = 5000;
}
