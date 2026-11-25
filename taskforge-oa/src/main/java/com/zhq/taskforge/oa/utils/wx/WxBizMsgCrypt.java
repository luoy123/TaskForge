package com.zhq.taskforge.oa.utils.wx;

import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import com.zhq.taskforge.oa.exception.AesException;

/**
 * 企业微信消息加解密（对照 pmhub WXBizMsgCrypt，Boot3 用 jakarta 无关，纯 JDK）。
 * <p>
 * URL 验证：SHA1(sort(token,timestamp,nonce,echostr)) → AES 解密 echostr → 校验 corpId → 返回明文。
 */
public class WxBizMsgCrypt {

    private final byte[] aesKey;
    private final String token;
    private final String receiveId;

    /**
     * @param token          回调 Token
     * @param encodingAesKey EncodingAESKey（43 字符）
     * @param receiveId      企业 corpId
     */
    public WxBizMsgCrypt(String token, String encodingAesKey, String receiveId) throws AesException {
        if (encodingAesKey == null || encodingAesKey.length() != 43) {
            throw new AesException(AesException.IllegalAesKey);
        }
        this.token = token;
        this.receiveId = receiveId;
        this.aesKey = Base64.getDecoder().decode(encodingAesKey + "=");
    }

    /**
     * 验证 URL：验签（含 echostr）+ 解密，返回明文消息。
     */
    public String verifyUrl(String msgSignature, String timeStamp, String nonce, String echoStr)
            throws AesException {
        String signature = SHA1.getSHA1(token, timeStamp, nonce, echoStr);
        if (!signature.equals(msgSignature)) {
            throw new AesException(AesException.ValidateSignatureError);
        }
        return decrypt(echoStr);
    }

    /**
     * 对 POST 密文验签并解密（encrypt 为消息体里的 Encrypt 字段）。
     */
    public String decryptMsg(String msgSignature, String timeStamp, String nonce, String encrypt)
            throws AesException {
        String signature = SHA1.getSHA1(token, timeStamp, nonce, encrypt);
        if (!signature.equals(msgSignature)) {
            throw new AesException(AesException.ValidateSignatureError);
        }
        return decrypt(encrypt);
    }

    private String decrypt(String text) throws AesException {
        byte[] original;
        try {
            Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
            SecretKeySpec keySpec = new SecretKeySpec(aesKey, "AES");
            IvParameterSpec iv = new IvParameterSpec(Arrays.copyOfRange(aesKey, 0, 16));
            cipher.init(Cipher.DECRYPT_MODE, keySpec, iv);
            byte[] encrypted = Base64.getDecoder().decode(text);
            original = cipher.doFinal(encrypted);
        } catch (Exception e) {
            throw new AesException(AesException.DecryptAESError);
        }

        String xmlContent;
        String fromReceiveId;
        try {
            byte[] bytes = PKCS7Encoder.decode(original);
            byte[] networkOrder = Arrays.copyOfRange(bytes, 16, 20);
            int msgLen = recoverNetworkBytesOrder(networkOrder);
            xmlContent = new String(Arrays.copyOfRange(bytes, 20, 20 + msgLen), PKCS7Encoder.CHARSET);
            fromReceiveId = new String(Arrays.copyOfRange(bytes, 20 + msgLen, bytes.length), PKCS7Encoder.CHARSET);
        } catch (Exception e) {
            throw new AesException(AesException.IllegalBuffer);
        }

        if (!fromReceiveId.equals(receiveId)) {
            throw new AesException(AesException.ValidateCorpidError);
        }
        return xmlContent;
    }

    private static int recoverNetworkBytesOrder(byte[] orderBytes) {
        int sourceNumber = 0;
        for (int i = 0; i < 4; i++) {
            sourceNumber <<= 8;
            sourceNumber |= orderBytes[i] & 0xff;
        }
        return sourceNumber;
    }
}
