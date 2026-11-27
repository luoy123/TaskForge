package com.zhq.taskforge.oa.config;

import java.util.concurrent.Executor;

import org.apache.rocketmq.client.producer.DefaultMQProducer;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

/**
 * RocketMQ 客户端与异步投递线程池配置（仅 taskforge.rocketmq.enabled=true 时生效）
 */
@Configuration
@ConditionalOnProperty(prefix = "taskforge.rocketmq", name = "enabled", havingValue = "true")
public class RocketMqConfig {

    @Bean(initMethod = "start", destroyMethod = "shutdown")
    public DefaultMQProducer defaultMQProducer(RocketMqProperties props) {
        DefaultMQProducer producer = new DefaultMQProducer(props.getProducerGroup());
        producer.setNamesrvAddr(props.getNameServer());
        producer.setSendMsgTimeout(props.getSendMsgTimeout());
        producer.setRetryTimesWhenSendFailed(2);
        return producer;
    }

    @Bean(name = "outboxExecutor")
    public Executor outboxExecutor() {
        ThreadPoolTaskExecutor exec = new ThreadPoolTaskExecutor();
        exec.setCorePoolSize(2);
        exec.setMaxPoolSize(8);
        exec.setQueueCapacity(1000);
        exec.setThreadNamePrefix("outbox-");
        exec.initialize();
        return exec;
    }
}
