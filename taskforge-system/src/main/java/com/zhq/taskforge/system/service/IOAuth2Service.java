package com.zhq.taskforge.system.service;

import com.zhq.taskforge.system.domain.OAuth2Client;

public interface IOAuth2Service {

    boolean isAgree(Long userId, String clientId);

    void agree(Long userId, String clientId);

    /** 查库；找不到返回 null。对外展示前务必清掉 secret */
    OAuth2Client getClient(String clientId);

    boolean checkClientSecret(String clientId, String clientSecret);

    /** 写入 Redis（绑定 clientId 与 userId，有效期 5 分钟）；返回 code */
    String createCode(Long userId, String clientId);

    /**
     * 读取并删除 code（一次性生效），同时校验 clientId 与颁发时一致。
     *
     * @return userId；无效/过期/clientId 不匹配返回 null
     */
    Long consumeCode(String code, String clientId);
}
