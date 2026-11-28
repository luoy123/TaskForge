package com.zhq.taskforge.workflow.domain.vo;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
public class WfInstanceVo {

    private String procInsId;

    private String procDefId;

    private String procDefName;

    private Integer procDefVersion;

    private String deploymentId;

    private String businessKey;

    private String startUserId;

    /** 进行中才有，多个节点用逗号拼 */
    private String currentNodeName;

    /** 进行中才有，多个办理人用逗号拼 */
    private String currentAssignee;

    /** 进行中才有，多个办理人昵称用逗号拼 */
    private String currentAssigneeName;

    /** 进行中 / 已完成 / 已驳回 / 已取消 */
    private String status;

    private String deleteReason;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date startTime;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date endTime;
}
