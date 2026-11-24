package com.zhq.taskforge.workflow.domain.bo;

import java.util.List;
import java.util.Map;

import lombok.Data;

/**
 * 办理任务入参（对照 pmhub WfTaskBo，字段可按需再扩）。
 */
@Data
public class WfTaskBo {

    /** Flowable 用户任务 id */
    private String taskId;

    /** 流程实例 id */
    private String procInsId;

    /** 办理意见 / 取消原因 */
    private String comment;

    /** 流程变量（可选） */
    private Map<String, Object> variables;

    /** 转办 / 委派的目标用户 id */
    private String userId;

    /** 抄送人 id 列表 */
    private List<Long> copyUserIds;
}
