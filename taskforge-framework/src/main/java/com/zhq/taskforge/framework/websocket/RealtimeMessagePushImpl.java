package com.zhq.taskforge.framework.websocket;

import org.springframework.stereotype.Component;

import com.zhq.taskforge.common.websocket.RealtimeMessagePush;

@Component
public class RealtimeMessagePushImpl implements RealtimeMessagePush {

    @Override
    public void push(Long userId, String json) {
        WebSocketUsers.sendJson(userId, json);
    }

    @Override
    public int onlineCount() {
        return WebSocketUsers.size();
    }
}
