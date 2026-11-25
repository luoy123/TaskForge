package com.zhq.taskforge.framework.websocket;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import jakarta.websocket.Session;

/**
 * 在线 WebSocket 会话。key = userId（对照 pmhub 用 sessionId，这里按计划改掉）。
 */
public final class WebSocketUsers {

    private static final Logger log = LoggerFactory.getLogger(WebSocketUsers.class);

    /** userId → Session */
    private static final Map<Long, Session> USERS = new ConcurrentHashMap<>();

    private WebSocketUsers() {
    }

    /**
     * 登记；若该用户已有连接，关闭旧的再放入新的。
     */
    public static void put(Long userId, Session session) {
        if (userId == null || session == null) {
            return;
        }
        Session old = USERS.put(userId, session);
        if (old != null && old.isOpen() && old != session) {
            try {
                old.close();
            } catch (IOException e) {
                log.warn("关闭旧 WebSocket 失败 userId={}", userId);
            }
        }
    }

    public static void remove(Long userId, Session session) {
        if (userId == null) {
            return;
        }
        USERS.computeIfPresent(userId, (id, current) -> current == session ? null : current);
    }

    public static int size() {
        return USERS.size();
    }

    /**
     * 定点推送；没有 Session 只打日志，不抛异常。
     */
    public static void sendJson(Long userId, String json) {
        if (userId == null) {
            return;
        }
        Session session = USERS.get(userId);
        if (session == null || !session.isOpen()) {
            log.debug("WebSocket 离线，跳过推送 userId={}", userId);
            return;
        }
        try {
            session.getBasicRemote().sendText(json);
        } catch (IOException e) {
            log.warn("WebSocket 发送失败 userId={}: {}", userId, e.getMessage());
        }
    }
}
