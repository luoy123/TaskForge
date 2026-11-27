package com.zhq.taskforge.oa.domain.dto;

import lombok.Data;

@Data
public class SiteMessagePayload {
    private String outboxId;
    // 收件人id
    private Long userId;
    // 站内信标题
    private String title;
    // 消息内容
    private String content;
    // business type
    private String bizType;
    // business id;
    private String bizId;

}
