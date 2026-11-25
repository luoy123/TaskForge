package com.zhq.taskforge.web.controller.oa;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.oa.config.WxCpProperties;
import com.zhq.taskforge.oa.exception.AesException;
import com.zhq.taskforge.oa.utils.wx.WxBizMsgCrypt;

import lombok.extern.slf4j.Slf4j;

/**
 * 企业微信回调（安全密文模式）。
 * <p>
 * GET 验 URL：SHA1(token,timestamp,nonce,echostr) + AES 解密，返回<strong>纯文本</strong>明文（不要包 R）。
 * POST：先验签再打日志，本 Sprint 不做业务处理。
 */
@RestController
@RequestMapping("/oa/wx/callback")
@Slf4j
public class WxCallbackController {

    private static final Pattern ENCRYPT_XML = Pattern.compile("<Encrypt><!\\[CDATA\\[(.+?)]]></Encrypt>");
    private static final Pattern ENCRYPT_PLAIN = Pattern.compile("<Encrypt>([^<]+)</Encrypt>");

    @Autowired
    private WxCpProperties wxCpProperties;

    @GetMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public String checkUrl(@RequestParam("msg_signature") String msgSignature,
            @RequestParam("timestamp") String timestamp,
            @RequestParam("nonce") String nonce,
            @RequestParam("echostr") String echoStr) {
        try {
            WxBizMsgCrypt crypt = buildCrypt();
            String plain = crypt.verifyUrl(msgSignature, timestamp, nonce, echoStr);
            log.info("企微回调 URL 验证通过");
            return plain;
        } catch (AesException e) {
            log.warn("企微回调 URL 验证失败: {}", e.getMessage());
            return e.getMessage();
        } catch (Exception e) {
            log.error("企微回调 URL 验证异常", e);
            return "error";
        }
    }

    /**
     * 接收事件/消息：先验签（含 Encrypt），本 Sprint 只打日志，返回空串。
     */
    @PostMapping(produces = MediaType.TEXT_PLAIN_VALUE)
    public String callback(@RequestParam("msg_signature") String msgSignature,
            @RequestParam("timestamp") String timestamp,
            @RequestParam("nonce") String nonce,
            @RequestParam(value = "Encrypt", required = false) String encryptParam,
            @RequestBody(required = false) String body) {
        try {
            String encrypt = StringUtils.hasText(encryptParam) ? encryptParam : extractEncrypt(body);
            if (!StringUtils.hasText(encrypt)) {
                log.warn("企微回调 POST 无 Encrypt，跳过解密; bodyLen={}", body == null ? 0 : body.length());
                return "";
            }
            WxBizMsgCrypt crypt = buildCrypt();
            String plain = crypt.decryptMsg(msgSignature, timestamp, nonce, encrypt);
            log.info("企微回调 POST 验签通过, plainLen={}", plain == null ? 0 : plain.length());
            return "";
        } catch (AesException e) {
            log.warn("企微回调 POST 验签/解密失败: {}", e.getMessage());
            return "";
        } catch (Exception e) {
            log.error("企微回调 POST 异常", e);
            return "";
        }
    }

    private WxBizMsgCrypt buildCrypt() throws AesException {
        return new WxBizMsgCrypt(wxCpProperties.getToken(), wxCpProperties.getAesKey(), wxCpProperties.getCorpId());
    }

    private static String extractEncrypt(String body) {
        if (!StringUtils.hasText(body)) {
            return null;
        }
        Matcher m = ENCRYPT_XML.matcher(body);
        if (m.find()) {
            return m.group(1);
        }
        m = ENCRYPT_PLAIN.matcher(body);
        if (m.find()) {
            return m.group(1);
        }
        return null;
    }
}
