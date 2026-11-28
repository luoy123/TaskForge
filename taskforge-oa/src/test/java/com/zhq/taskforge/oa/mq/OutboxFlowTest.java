package com.zhq.taskforge.oa.mq;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.Executor;

import org.apache.rocketmq.client.consumer.listener.ConsumeConcurrentlyStatus;
import org.apache.rocketmq.common.message.MessageExt;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.alibaba.fastjson2.JSON;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.oa.config.RocketMqProperties;
import com.zhq.taskforge.oa.domain.MessageOutbox;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.domain.dto.SiteMessagePayload;
import com.zhq.taskforge.oa.mapper.MessageOutboxMapper;
import com.zhq.taskforge.oa.service.IMessageOutboxService;
import com.zhq.taskforge.oa.service.impl.DbMessageSender;
import com.zhq.taskforge.oa.service.impl.MessageOutboxServiceImpl;
import com.zhq.taskforge.oa.service.impl.QueueMessageSender;
import com.zhq.taskforge.oa.service.impl.WxMessageSender;

class OutboxFlowTest {

    private RocketMqProperties props;
    private MessageOutboxMapper outboxMapper;
    private RocketMqProducer rocketMqProducer;
    private IMessageOutboxService outboxService;
    private DbMessageSender dbMessageSender;

    @BeforeEach
    void setUp() {
        props = new RocketMqProperties();
        props.setEnabled(true);
        props.setTopic("TF_SITE_MESSAGE");
        props.setTag("site_message");
        props.setMaxRetry(3);

        outboxMapper = mock(MessageOutboxMapper.class);
        rocketMqProducer = mock(RocketMqProducer.class);
        outboxService = mock(IMessageOutboxService.class);
        dbMessageSender = mock(DbMessageSender.class);
    }

    @Test
    void queueSender_enqueuesAndDispatchesWhenEnabled() {
        OutboxDispatcher dispatcher = mock(OutboxDispatcher.class);
        QueueMessageSender sender = new QueueMessageSender();
        ReflectionTestUtils.setField(sender, "outboxService", outboxService);
        ReflectionTestUtils.setField(sender, "mqProperties", props);
        ReflectionTestUtils.setField(sender, "outboxDispatcher", dispatcher);
        ReflectionTestUtils.setField(sender, "outboxExecutor", (Executor) Runnable::run);

        sender.send(10L, "测试标题", "测试内容", "task_assign", "T100");

        verify(outboxService).enqueue(any(MessageOutbox.class));
        verify(dispatcher).trySend(anyString());
    }

    @Test
    void queueSender_onlyEnqueuesWhenDisabled() {
        props.setEnabled(false);
        OutboxDispatcher dispatcher = mock(OutboxDispatcher.class);
        QueueMessageSender sender = new QueueMessageSender();
        ReflectionTestUtils.setField(sender, "outboxService", outboxService);
        ReflectionTestUtils.setField(sender, "mqProperties", props);
        ReflectionTestUtils.setField(sender, "outboxDispatcher", dispatcher);
        ReflectionTestUtils.setField(sender, "outboxExecutor", (Executor) Runnable::run);

        sender.send(10L, "测试标题", "测试内容", "task_assign", "T100");

        verify(outboxService).enqueue(any(MessageOutbox.class));
        verify(dispatcher, never()).trySend(anyString());
    }

    @Test
    void dispatcher_marksSentOnSuccess() throws Exception {
        MessageOutbox row = new MessageOutbox();
        row.setId("ob-1");
        row.setBody("{\"outboxId\":\"ob-1\"}");
        row.setStatus(MessageOutbox.PENDING);
        row.setRetryCount(0);

        when(outboxMapper.selectById("ob-1")).thenReturn(row);
        when(rocketMqProducer.send("ob-1", row.getBody())).thenReturn("MSG-001");
        when(outboxMapper.casUpdate("ob-1", MessageOutbox.PENDING, MessageOutbox.SENT, "MSG-001", null, 0))
                .thenReturn(1);

        OutboxDispatcher dispatcher = new OutboxDispatcher();
        ReflectionTestUtils.setField(dispatcher, "outboxMapper", outboxMapper);
        ReflectionTestUtils.setField(dispatcher, "rocketMqProducer", rocketMqProducer);
        ReflectionTestUtils.setField(dispatcher, "props", props);

        dispatcher.trySend("ob-1");

        verify(outboxMapper).casUpdate("ob-1", MessageOutbox.PENDING, MessageOutbox.SENT, "MSG-001", null, 0);
    }

    @Test
    void dispatcher_incrementsRetryAndMarksFailedAtMaxRetry() throws Exception {
        MessageOutbox row = new MessageOutbox();
        row.setId("ob-2");
        row.setBody("{}");
        row.setStatus(MessageOutbox.PENDING);
        row.setRetryCount(2);

        when(outboxMapper.selectById("ob-2")).thenReturn(row);
        when(rocketMqProducer.send("ob-2", "{}")).thenThrow(new RuntimeException("broker down"));

        OutboxDispatcher dispatcher = new OutboxDispatcher();
        ReflectionTestUtils.setField(dispatcher, "outboxMapper", outboxMapper);
        ReflectionTestUtils.setField(dispatcher, "rocketMqProducer", rocketMqProducer);
        ReflectionTestUtils.setField(dispatcher, "props", props);

        dispatcher.trySend("ob-2");

        verify(outboxMapper).casUpdate(
                eq("ob-2"),
                eq(MessageOutbox.PENDING),
                eq(MessageOutbox.FAILED),
                isNull(),
                eq("broker down"),
                eq(3));
    }

    @Test
    void consumer_deliversAtomicallyOnce_andSkipsIdempotentlyOnDuplicate() {
        SiteMessagePayload payload = new SiteMessagePayload();
        payload.setOutboxId("ob-3");
        payload.setUserId(1L);
        payload.setTitle("指派");
        payload.setContent("内容");
        payload.setBizType("task_assign");
        payload.setBizId("99");

        MessageExt msg = new MessageExt();
        msg.setMsgId("MQ-3");
        msg.setBody(JSON.toJSONString(payload).getBytes(StandardCharsets.UTF_8));

        WxMessageSender wxSender = mock(WxMessageSender.class);
        SiteMessageConsumer consumer = new SiteMessageConsumer();
        ReflectionTestUtils.setField(consumer, "props", props);
        ReflectionTestUtils.setField(consumer, "dbMessageSender", dbMessageSender);
        ReflectionTestUtils.setField(consumer, "outboxService", outboxService);
        ReflectionTestUtils.setField(consumer, "wxMessageSender", wxSender);

        SiteMessage saved = new SiteMessage();
        saved.setId("sm-1");
        saved.setUserId(1L);

        // 首次消费：consumeOnce 原子抢占成功并返回已落库消息 -> 触发实时推送与企微推送
        when(outboxService.consumeOnce(any(SiteMessagePayload.class))).thenReturn(saved, (SiteMessage) null);

        ConsumeConcurrentlyStatus first = consumer.onMessages(List.of(msg), null);
        assertEquals(ConsumeConcurrentlyStatus.CONSUME_SUCCESS, first);
        verify(dbMessageSender, times(1)).pushRealtime(saved);
        verify(wxSender, times(1)).pushWeCom(1L, "指派", "内容");

        // 重复投递：consumeOnce CAS 返回 null -> 幂等跳过，不再推送
        ConsumeConcurrentlyStatus second = consumer.onMessages(List.of(msg), null);
        assertEquals(ConsumeConcurrentlyStatus.CONSUME_SUCCESS, second);
        verify(dbMessageSender, times(1)).pushRealtime(any());
        verify(wxSender, times(1)).pushWeCom(any(), any(), any());
    }

    @Test
    void service_consumeOnce_usesCasClaimBeforeSavingSiteMessage() {
        MessageOutboxServiceImpl service = new MessageOutboxServiceImpl();
        ReflectionTestUtils.setField(service, "outboxMapper", outboxMapper);
        ReflectionTestUtils.setField(service, "dbMessageSender", dbMessageSender);

        SiteMessagePayload payload = new SiteMessagePayload();
        payload.setOutboxId("ob-cas");
        payload.setUserId(7L);
        payload.setTitle("审批通过");
        payload.setContent("已通过");
        payload.setBizType("approve_pass");
        payload.setBizId("P-1");

        SiteMessage expected = new SiteMessage();
        expected.setId("sm-cas");
        when(outboxMapper.markDone("ob-cas")).thenReturn(1, 0);
        when(dbMessageSender.saveOnly(7L, "审批通过", "已通过", "approve_pass", "P-1")).thenReturn(expected);

        SiteMessage first = service.consumeOnce(payload);
        assertNotNull(first);
        assertEquals("sm-cas", first.getId());

        // 并发/重复消费：markDone CAS 返回 0 -> 绝不重复落库
        SiteMessage duplicate = service.consumeOnce(payload);
        assertNull(duplicate);
        verify(dbMessageSender, times(1)).saveOnly(7L, "审批通过", "已通过", "approve_pass", "P-1");
    }

    @Test
    void consumer_retriesThenMarksFailedAndAcksAtMaxRetry() {
        SiteMessagePayload payload = new SiteMessagePayload();
        payload.setOutboxId("ob-4");
        payload.setUserId(2L);
        payload.setTitle("失败测试");

        when(outboxService.consumeOnce(any(SiteMessagePayload.class)))
                .thenThrow(new RuntimeException("db error"));

        SiteMessageConsumer consumer = new SiteMessageConsumer();
        ReflectionTestUtils.setField(consumer, "props", props);
        ReflectionTestUtils.setField(consumer, "dbMessageSender", dbMessageSender);
        ReflectionTestUtils.setField(consumer, "outboxService", outboxService);

        // 第 1 次失败（reconsumeTimes=0 -> attempt=1 < 3）：要求重试
        MessageExt firstAttempt = new MessageExt();
        firstAttempt.setMsgId("MQ-4");
        firstAttempt.setReconsumeTimes(0);
        firstAttempt.setBody(JSON.toJSONString(payload).getBytes(StandardCharsets.UTF_8));

        assertEquals(ConsumeConcurrentlyStatus.RECONSUME_LATER,
                consumer.onMessages(List.of(firstAttempt), null));
        verify(outboxService).recordConsumeRetry("ob-4", "db error", 1);

        // 第 3 次失败（reconsumeTimes=2 -> attempt=3 >= 3）：标 FAILED 并 ACK 停止刷屏
        MessageExt lastAttempt = new MessageExt();
        lastAttempt.setMsgId("MQ-4");
        lastAttempt.setReconsumeTimes(2);
        lastAttempt.setBody(JSON.toJSONString(payload).getBytes(StandardCharsets.UTF_8));

        assertEquals(ConsumeConcurrentlyStatus.CONSUME_SUCCESS,
                consumer.onMessages(List.of(lastAttempt), null));
        verify(outboxService).markFailed("ob-4", "db error", 3);
    }

    @Test
    void service_resetToPending_rejectsNonFailedStatus() {
        MessageOutbox sentRow = new MessageOutbox();
        sentRow.setId("ob-5");
        sentRow.setStatus(MessageOutbox.SENT);
        when(outboxMapper.selectById("ob-5")).thenReturn(sentRow);

        MessageOutboxServiceImpl service = new MessageOutboxServiceImpl();
        ReflectionTestUtils.setField(service, "outboxMapper", outboxMapper);

        assertThrows(ServiceException.class, () -> service.resetToPending("ob-5"));
        verify(outboxMapper, never()).resetToPending(anyString());
    }
}
