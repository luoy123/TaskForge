package com.zhq.taskforge.oa.wx;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.zhq.taskforge.oa.config.WxCpProperties;

import lombok.extern.slf4j.Slf4j;

/**
 * 企业微信最小客户端：gettoken + message/send（文本）。
 */
@Component
@ConditionalOnProperty(prefix = "wx.cp", name = "enabled", havingValue = "true")
@Slf4j
public class WxCpClient {

    private static final String GET_TOKEN =
            "https://qyapi.weixin.qq.com/cgi-bin/gettoken";
    private static final String SEND_MSG =
            "https://qyapi.weixin.qq.com/cgi-bin/message/send";

    @Autowired
    private WxCpProperties props;

    private final AtomicReference<CachedToken> cached = new AtomicReference<>();

    public void sendText(String touser, String content) {
        if (!StringUtils.hasText(touser)) {
            throw new IllegalArgumentException("touser 为空");
        }
        String token = accessToken();
        JSONObject body = new JSONObject();
        body.put("touser", touser);
        body.put("msgtype", "text");
        body.put("agentid", props.getAgentId());
        JSONObject text = new JSONObject();
        text.put("content", content == null ? "" : content);
        body.put("text", text);
        body.put("safe", 0);

        String url = SEND_MSG + "?access_token=" + URLEncoder.encode(token, StandardCharsets.UTF_8);
        String resp = postJson(url, body.toJSONString());
        JSONObject json = JSON.parseObject(resp);
        int err = json == null ? -1 : json.getIntValue("errcode");
        if (err != 0) {
            throw new IllegalStateException("企微 message/send 失败: " + resp);
        }
        log.info("企微文本消息已发送 touser={}, msgid={}", touser, json.getString("msgid"));
    }

    private String accessToken() {
        CachedToken cur = cached.get();
        long now = System.currentTimeMillis();
        if (cur != null && cur.expireAtMs > now + 60_000L) {
            return cur.token;
        }
        String q = "corpid=" + URLEncoder.encode(props.getCorpId(), StandardCharsets.UTF_8)
                + "&corpsecret=" + URLEncoder.encode(props.getSecret(), StandardCharsets.UTF_8);
        String resp = get(GET_TOKEN + "?" + q);
        JSONObject json = JSON.parseObject(resp);
        if (json == null || json.getIntValue("errcode") != 0) {
            throw new IllegalStateException("企微 gettoken 失败: " + resp);
        }
        String token = json.getString("access_token");
        int expires = json.getIntValue("expires_in", 7200);
        cached.set(new CachedToken(token, now + expires * 1000L));
        return token;
    }

    private static String get(String url) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(15000);
            return readBody(conn);
        } catch (Exception e) {
            throw new IllegalStateException("企微 GET 失败: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String postJson(String url, String json) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            conn.setConnectTimeout(8000);
            conn.setReadTimeout(15000);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
            try (OutputStream os = conn.getOutputStream()) {
                os.write(bytes);
            }
            return readBody(conn);
        } catch (Exception e) {
            throw new IllegalStateException("企微 POST 失败: " + e.getMessage(), e);
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private static String readBody(HttpURLConnection conn) throws Exception {
        int code = conn.getResponseCode();
        InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        if (in == null) {
            return "";
        }
        try (InputStream stream = in) {
            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private record CachedToken(String token, long expireAtMs) {
    }
}
