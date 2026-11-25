package com.zhq.taskforge.oa.service.impl;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.mapper.SiteMessageMapper;
import com.zhq.taskforge.oa.service.MessageSender;

import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
public class DbMessageSender implements MessageSender {

    @Autowired
    private SiteMessageMapper siteMessageMapper;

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
    }
}
