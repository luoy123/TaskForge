package com.zhq.taskforge.workflow.domain.vo;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

/**
 * 待办 / 已办流程任务视图对象。
 */
@Data
public class WfTaskVo {

    private String taskId;

    private String taskName;

    private String procInsId;

    private String procDefId;

    private String procDefName;

    private String businessKey;

    private String assignee;

    private String assigneeName;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date createTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date finishTime;
}
