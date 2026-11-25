package com.zhq.taskforge.framework.websocket;

import java.io.IOException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.zhq.taskforge.common.core.domain.model.LoginUser;
import com.zhq.taskforge.framework.web.service.TokenService;

import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnMessage;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.ServerEndpoint;

/**
 * 端点：/websocket/message?token=JWT
 * <p>
 * 对照 pmhub WebSocketServer；差异：握手验 JWT、按 userId 入表。
 * {@code @Component} 让 ServerEndpointExporter 能扫到并注册路径。
 */
@Component
@ServerEndpoint(value = "/websocket/message", configurator = WebSocketSpringConfigurator.class)
public class WebSocketServer {

    private static final Logger log = LoggerFactory.getLogger(WebSocketServer.class);

    /** 本连接绑定的用户；关闭时用来 remove */
    private Long userId;

    @Autowired
    private TokenService tokenService;

    @OnOpen
    public void onOpen(Session session) throws IOException {
        if (tokenService == null) {
            tokenService = WebSocketSpringConfigurator.getBean(TokenService.class);
        }

        String token = queryParam(session, "token");
        LoginUser loginUser = tokenService.getLoginUserByJwt(token);
        if (loginUser == null || loginUser.getUserId() == null) {
            log.warn("WebSocket 握手失败：token 无效");
            session.close();
            return;
        }

        this.userId = loginUser.getUserId();
        WebSocketUsers.put(this.userId, session);
        log.info("WebSocket 已连接 userId={}, online={}", this.userId, WebSocketUsers.size());
        try {
            session.getBasicRemote().sendText("{\"type\":\"connected\"}");
        } catch (IOException ignored) {
        }
    }

    @OnClose
    public void onClose(Session session) {
        if (userId != null) {
            WebSocketUsers.remove(userId, session);
            log.info("WebSocket 断开 userId={}, online={}", userId, WebSocketUsers.size());
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        log.warn("WebSocket 异常 userId={}: {}", userId, error.toString());
        if (userId != null) {
            WebSocketUsers.remove(userId, session);
        }
        try {
            if (session != null && session.isOpen()) {
                session.close();
            }
        } catch (IOException ignored) {
        }
    }

    /**
     * 客户端心跳可发 ping；服务端回 pong。业务推送不走这里。
     */
    @OnMessage
    public void onMessage(String message, Session session) {
        if ("ping".equalsIgnoreCase(message)) {
            try {
                session.getBasicRemote().sendText("pong");
            } catch (IOException ignored) {
            }
        }
    }

    private static String queryParam(Session session, String name) {
        Map<String, List<String>> map = session.getRequestParameterMap();
        List<String> values = map.get(name);
        if (values == null || values.isEmpty()) {
            return null;
        }
        return URLDecoder.decode(values.get(0), StandardCharsets.UTF_8);
    }
}
