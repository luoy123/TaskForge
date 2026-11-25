package com.zhq.taskforge.oa.utils.wx;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/** 企微 PKCS7 补位（对照 pmhub PKCS7Encoder）。 */
final class PKCS7Encoder {

    static final Charset CHARSET = StandardCharsets.UTF_8;
    private static final int BLOCK_SIZE = 32;

    private PKCS7Encoder() {
    }

    static byte[] encode(int count) {
        int amountToPad = BLOCK_SIZE - (count % BLOCK_SIZE);
        if (amountToPad == 0) {
            amountToPad = BLOCK_SIZE;
        }
        char padChr = (char) (amountToPad & 0xFF);
        byte[] pad = new byte[amountToPad];
        Arrays.fill(pad, (byte) padChr);
        return pad;
    }

    static byte[] decode(byte[] decrypted) {
        int pad = decrypted[decrypted.length - 1] & 0xFF;
        if (pad < 1 || pad > 32) {
            pad = 0;
        }
        return Arrays.copyOfRange(decrypted, 0, decrypted.length - pad);
    }
}
