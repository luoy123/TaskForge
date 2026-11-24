package com.zhq.taskforge.common.core.domain.model;

import lombok.Data;

/**
 * 自助注册入参。
 */
@Data
public class RegisterBody {

    private String username;

    private String password;

    /** 验证码（本 Sprint 可不校验） */
    private String code;

    private String uuid;
}
