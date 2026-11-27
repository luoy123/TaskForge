package com.zhq.taskforge.oa.config;

import java.util.HashMap;
import java.util.Map;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import lombok.Data;

/**
 * 企业微信应用配置（wx.cp.*）。
 */
@Data
@Component
@ConfigurationProperties(prefix = "wx.cp")
public class WxCpProperties {

    /** false 时不发企微 HTTP；回调验签仍可用配置里的 token/aesKey */
    private boolean enabled = false;

    private String corpId;

    private Integer agentId;

    private String secret;

    /** 回调签名 token */
    private String token;

    /** EncodingAESKey（43 字符） */
    private String aesKey;

    /**
     * 找不到映射时的兜底接收人（企微成员 userid）。
     * 生产应尽量用 {@link #userMapping}，避免所有人消息打到同一账号。
     */
    private String defaultTouser;

    /**
     * TaskForge 用户主键 → 企微成员 userid。
     * 例：user-mapping: { 1: "ZhongHuaQiang" }
     */
    private Map<Long, String> userMapping = new HashMap<>();
}
