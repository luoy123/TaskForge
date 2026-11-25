package com.zhq.taskforge.oa.utils.wx;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.Base64;
import java.util.Random;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.Test;

import com.zhq.taskforge.oa.exception.AesException;

/**
 * 密文模式 URL 验证：签名含 echostr + AES 解密 + corpId 校验。
 */
class WxBizMsgCryptTest {

    private static final String TOKEN = "JUERpv18O11mm";
    private static final String AES_KEY = "9LvzP8ri6NRigCB0jF1Lh2C0heTcMeKEUWIBWF8Lo1J";
    private static final String CORP_ID = "ww5635c3b2849b0d86";

    @Test
    void verifyUrl_ok() throws Exception {
        String plain = "hello_wecom_echo";
        String echoStr = encryptEcho(plain, CORP_ID);
        String ts = "1710000000";
        String nonce = "nonce123";
        String signature = SHA1.getSHA1(TOKEN, ts, nonce, echoStr);

        WxBizMsgCrypt crypt = new WxBizMsgCrypt(TOKEN, AES_KEY, CORP_ID);
        assertEquals(plain, crypt.verifyUrl(signature, ts, nonce, echoStr));
    }

    @Test
    void verifyUrl_badSignature() throws Exception {
        String echoStr = encryptEcho("x", CORP_ID);
        WxBizMsgCrypt crypt = new WxBizMsgCrypt(TOKEN, AES_KEY, CORP_ID);
        assertThrows(AesException.class, () -> crypt.verifyUrl("bad", "1", "2", echoStr));
    }

    /** 对照官方结构：random(16) + netLen(4) + msg + corpId + PKCS7 */
    private static String encryptEcho(String text, String corpId) throws Exception {
        byte[] aesKey = Base64.getDecoder().decode(AES_KEY + "=");
        byte[] random = new byte[16];
        new Random(1).nextBytes(random);
        for (int i = 0; i < 16; i++) {
            random[i] = (byte) ('A' + (i % 26));
        }
        byte[] textBytes = text.getBytes(PKCS7Encoder.CHARSET);
        byte[] corpBytes = corpId.getBytes(PKCS7Encoder.CHARSET);
        byte[] netLen = new byte[4];
        int len = textBytes.length;
        netLen[0] = (byte) (len >> 24 & 0xFF);
        netLen[1] = (byte) (len >> 16 & 0xFF);
        netLen[2] = (byte) (len >> 8 & 0xFF);
        netLen[3] = (byte) (len & 0xFF);

        byte[] unpadded = concat(random, netLen, textBytes, corpBytes);
        byte[] pad = PKCS7Encoder.encode(unpadded.length);
        byte[] unencrypted = concat(unpadded, pad);

        Cipher cipher = Cipher.getInstance("AES/CBC/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(aesKey, "AES"),
                new IvParameterSpec(Arrays.copyOfRange(aesKey, 0, 16)));
        return Base64.getEncoder().encodeToString(cipher.doFinal(unencrypted));
    }

    private static byte[] concat(byte[]... parts) {
        int n = 0;
        for (byte[] p : parts) {
            n += p.length;
        }
        byte[] out = new byte[n];
        int off = 0;
        for (byte[] p : parts) {
            System.arraycopy(p, 0, out, off, p.length);
            off += p.length;
        }
        return out;
    }
}
