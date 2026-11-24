package com.zhq.taskforge.workflow.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFilter;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data 
@TableName(value = "pmhub_wf_model_deploy")
public class WfModelDeploy {

    @TableId (type = IdType.ASSIGN_UUID)
    private String id;

    private String modelId;
    /**是否部署 0：未部署 1：部署 */
    private Integer deployed;

    private String createdBy;
    @JsonFormat (pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    private String updatedBy;
    @JsonFormat (pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedTime;

}
