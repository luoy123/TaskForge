package com.zhq.taskforge.common.websocket;

/**
 * 站内实时推送。framework 用 WebSocket 实现；没连上就静默跳过。
 */
public interface RealtimeMessagePush {

    /**
     * @param userId 接收人
     * @param json   已序列化好的文本（前端按 JSON 解析）
     */
    void push(Long userId, String json);

    /** 当前 WebSocket 连接数（不是 Redis 在线用户） */
    int onlineCount();
}
