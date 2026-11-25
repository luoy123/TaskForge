package com.zhq.taskforge.oa.utils.wx;

import java.security.MessageDigest;
import java.util.Arrays;

import com.zhq.taskforge.oa.exception.AesException;

/** 企微消息签名 SHA1（对照 pmhub SHA1）。 */
final class SHA1 {

    private SHA1() {
    }

    static String getSHA1(String token, String timestamp, String nonce, String encrypt) throws AesException {
        try {
            String[] array = new String[] { token, timestamp, nonce, encrypt };
            Arrays.sort(array);
            StringBuilder sb = new StringBuilder();
            for (String s : array) {
                sb.append(s);
            }
            MessageDigest md = MessageDigest.getInstance("SHA-1");
            byte[] digest = md.digest(sb.toString().getBytes(PKCS7Encoder.CHARSET));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                String shaHex = Integer.toHexString(b & 0xFF);
                if (shaHex.length() < 2) {
                    hex.append('0');
                }
                hex.append(shaHex);
            }
            return hex.toString();
        } catch (Exception e) {
            throw new AesException(AesException.ComputeSignatureError);
        }
    }
}
