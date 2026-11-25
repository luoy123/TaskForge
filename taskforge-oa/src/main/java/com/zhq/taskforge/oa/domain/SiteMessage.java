package com.zhq.taskforge.oa.domain;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

/**
 * 站内信。表 pmhub_task_message_deal（Sprint U 补列）。
 */
@Data
@TableName("pmhub_task_message_deal")
public class SiteMessage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public static final int UNREAD = 0;
    public static final int READ = 1;

    public static final String BIZ_TASK_ASSIGN = "task_assign";
    public static final String BIZ_TASK_OVERDUE = "task_overdue";
    public static final String BIZ_APPROVE_PASS = "approve_pass";
    public static final String BIZ_APPROVE_REJECT = "approve_reject";
    public static final String BIZ_APPROVE_TODO = "approve_todo";

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 兼容旧列，可空 */
    private String taskId;
    private String instanceId;
    private String assignee;

    private Long userId;
    private String title;
    private String content;
    /** 0 未读 / 1 已读 */
    private Integer readFlag;
    private String bizType;
    private String bizId;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;
}
