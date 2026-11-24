package com.zhq.taskforge.workflow.domain;

import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
@TableName("pmhub_materials_approval_set")
public class MaterialsApprovalSet {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 业务类型：物料报废固定 materials_scrap */
    private String type;

    private String approved;

    @TableField(value = "definition_id", updateStrategy = FieldStrategy.IGNORED)
    private String definitionId;

    @TableField(value = "deployment_id", updateStrategy = FieldStrategy.IGNORED)
    private String deploymentId;

    private String createdBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    private String updatedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedTime;

    /** 物料 id */
    private String extraId;
}
