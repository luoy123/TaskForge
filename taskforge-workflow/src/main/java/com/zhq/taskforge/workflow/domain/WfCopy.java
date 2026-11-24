package com.zhq.taskforge.workflow.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnore;

import lombok.Data;

/**
 * 流程抄送（pmhub_wf_copy）。
 */
@Data
@TableName("pmhub_wf_copy")
public class WfCopy {

    @TableId(type = IdType.ASSIGN_UUID)
    private String copyId;

    private String title;

    /** 流程定义 id */
    private String processId;

    private String processName;

    /** 分类编码 */
    private String categoryId;

    private String deploymentId;

    private String instanceId;

    private String taskId;

    /** 被抄送人 */
    private Long userId;

    /** 抄送人 */
    private Long originatorId;

    private String originatorName;

    private String createBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    private String updateBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    @TableLogic(value = "0", delval = "2")
    @JsonIgnore
    private String delFlag;
}
