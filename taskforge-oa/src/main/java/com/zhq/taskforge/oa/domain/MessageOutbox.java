package com.zhq.taskforge.oa.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import lombok.Data;

@Data
@TableName("tf_message_outbox")
public class MessageOutbox {
    public static final int PENDING = 0;
    public static final int SENT = 1;
    public static final int DONE = 2;
    public static final int FAILED = 3;

    @TableId(type = IdType.INPUT)
    private String id;
    private String topic;
    private String tag;
    private String body;
    private Integer status;
    private Integer retryCount;
    private String errorMsg;
    private String mqMsgId;
    private LocalDateTime createdTime;
    private LocalDateTime updatedTime;

}
