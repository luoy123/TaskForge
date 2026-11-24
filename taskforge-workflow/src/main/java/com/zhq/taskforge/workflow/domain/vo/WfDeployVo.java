package com.zhq.taskforge.workflow.domain.vo;

import java.util.Date;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
public class WfDeployVo {

    private String definitionId;

    private String processKey;

    private String processName;

    private Integer version;

    /** 部署上的分类编码 */
    private String category;

    private String deploymentId;

    private Boolean suspended;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private Date deploymentTime;

    /** 部署时快照的表单名，多个用逗号拼 */
    private String formNames;

    /** 该版本运行中的实例数 */
    private Long runningCount;
}
