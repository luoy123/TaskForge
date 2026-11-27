package com.zhq.taskforge.oa.service.impl;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.alibaba.fastjson2.JSON;
import com.zhq.taskforge.common.websocket.RealtimeMessagePush;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.mapper.SiteMessageMapper;
import com.zhq.taskforge.oa.service.MessageSender;

import lombok.extern.slf4j.Slf4j;

/**
 * 站内信直发实现（写收件箱 + 实时 WebSocket 推送）。
 * 注意：Sprint W 起业务侧统一走 @Primary 的 QueueMessageSender；本类仅供 SiteMessageConsumer 或直发测试按具体类注入。
 */
@Service
@Slf4j
public class DbMessageSender implements MessageSender {

    @Autowired
    private SiteMessageMapper siteMessageMapper;

    @Autowired(required = false)
    private RealtimeMessagePush realtimeMessagePush;

    @Override
    public void send(Long userId, String title, String content, String bizType, String bizId) {
        if (userId == null) {
            log.warn("站内信跳过：userId 为空, bizType={}, bizId={}", bizType, bizId);
            return;
        }
        SiteMessage msg = new SiteMessage();
        msg.setUserId(userId);
        msg.setTitle(StringUtils.hasText(title) ? title : "(无标题)");
        msg.setContent(content);
        msg.setReadFlag(SiteMessage.UNREAD);
        msg.setBizType(bizType);
        msg.setBizId(bizId);
        msg.setCreatedTime(LocalDateTime.now());
        if (SiteMessage.BIZ_TASK_ASSIGN.equals(bizType) || SiteMessage.BIZ_TASK_OVERDUE.equals(bizType)) {
            msg.setTaskId(bizId);
        }
        if (SiteMessage.BIZ_APPROVE_PASS.equals(bizType)
                || SiteMessage.BIZ_APPROVE_REJECT.equals(bizType)
                || SiteMessage.BIZ_APPROVE_TODO.equals(bizType)) {
            msg.setInstanceId(bizId);
        }
        siteMessageMapper.insert(msg);
        log.debug("站内信已写 userId={}, bizType={}, id={}", userId, bizType, msg.getId());
        pushRealtime(msg);
    }

    private void pushRealtime(SiteMessage msg) {
        if (realtimeMessagePush == null || msg.getUserId() == null) {
            return;
        }
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("id", msg.getId());
            body.put("title", msg.getTitle());
            body.put("content", msg.getContent());
            body.put("bizType", msg.getBizType());
            body.put("bizId", msg.getBizId());
            body.put("readFlag", msg.getReadFlag());
            realtimeMessagePush.push(msg.getUserId(), JSON.toJSONString(body));
        } catch (Exception e) {
            log.warn("实时推送失败 userId={}: {}", msg.getUserId(), e.getMessage());
        }
    }
}
