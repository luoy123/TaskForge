package com.zhq.taskforge.oa.service.impl;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import com.zhq.taskforge.oa.config.WxCpProperties;
import com.zhq.taskforge.oa.service.MessageSender;
import com.zhq.taskforge.oa.wx.WxCpClient;

import lombok.extern.slf4j.Slf4j;

/**
 * 企微推送：先落库，再调 message/send 文本消息。
 * Sprint W 后不再 @Primary（业务入口是 QueueMessageSender）；可由直调或 DbMessageSender 旁路触发。
 */
@Service
@ConditionalOnProperty(prefix = "wx.cp", name = "enabled", havingValue = "true")
@Slf4j
public class WxMessageSender implements MessageSender {

    @Autowired
    private DbMessageSender dbMessageSender;

    @Autowired
    private WxCpProperties wxCpProperties;

    @Autowired
    private WxCpClient wxCpClient;

    @Override
    public void send(Long userId, String title, String content, String bizType, String bizId) {
        dbMessageSender.send(userId, title, content, bizType, bizId);
        pushWeCom(userId, title, content);
    }

    /** 仅推企微（不再写库），供 MQ 消费落库后调用。 */
    public void pushWeCom(Long userId, String title, String content) {
        String touser = resolveTouser(userId);
        if (!StringUtils.hasText(touser)) {
            log.warn("企微跳过：userId={} 无映射且未配置 default-touser", userId);
            return;
        }
        try {
            String text = (title == null ? "" : title) + "\n" + (content == null ? "" : content);
            wxCpClient.sendText(touser, text);
        } catch (Exception e) {
            log.warn("企微推送失败（已落库） userId={}: {}", userId, e.getMessage());
        }
    }

    /** 优先 user-mapping，其次 default-touser。 */
    private String resolveTouser(Long userId) {
        if (userId != null && wxCpProperties.getUserMapping() != null) {
            String mapped = wxCpProperties.getUserMapping().get(userId);
            if (StringUtils.hasText(mapped)) {
                return mapped.trim();
            }
        }
        return wxCpProperties.getDefaultTouser();
    }
}
