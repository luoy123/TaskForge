package com.zhq.taskforge.oa.exception;

/**
 * 企微加解密异常（对照 pmhub AesException）。
 */
public class AesException extends Exception {

    public static final int ValidateSignatureError = -40001;
    public static final int ComputeSignatureError = -40003;
    public static final int IllegalAesKey = -40004;
    public static final int ValidateCorpidError = -40005;
    public static final int DecryptAESError = -40007;
    public static final int IllegalBuffer = -40008;

    private final int code;

    public AesException(int code) {
        super(messageOf(code));
        this.code = code;
    }

    public int getCode() {
        return code;
    }

    private static String messageOf(int code) {
        return switch (code) {
            case ValidateSignatureError -> "签名验证错误";
            case ComputeSignatureError -> "sha加密生成签名失败";
            case IllegalAesKey -> "SymmetricKey非法";
            case ValidateCorpidError -> "corpid校验失败";
            case DecryptAESError -> "aes解密失败";
            case IllegalBuffer -> "解密后得到的buffer非法";
            default -> "aes error";
        };
    }
}
