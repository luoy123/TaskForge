package com.zhq.taskforge.oa.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Service;

import com.zhq.taskforge.oa.config.WxCpProperties;
import com.zhq.taskforge.oa.service.MessageSender;

import lombok.extern.slf4j.Slf4j;

/**
 * enabled=true 时作为主实现：先落库，再占位推送（本 Sprint 不发模板卡片）。
 */
@Service
@Primary
@ConditionalOnProperty(prefix = "wx.cp", name = "enabled", havingValue = "true")
@Slf4j
public class WxMessageSender implements MessageSender {

    @Autowired
    private DbMessageSender dbMessageSender;

    @Autowired
    private WxCpProperties wxCpProperties;

    @Override
    public void send(Long userId, String title, String content, String bizType, String bizId) {
        dbMessageSender.send(userId, title, content, bizType, bizId);
        try {
            String text = title + "\n" + (content == null ? "" : content);
            log.info("企微推送(占位) agentId={}, corpId={}, userId={}, text={}",
                    wxCpProperties.getAgentId(), wxCpProperties.getCorpId(), userId, text);
        } catch (Exception e) {
            log.warn("企微推送失败（已落库）: {}", e.getMessage());
        }
    }
}
