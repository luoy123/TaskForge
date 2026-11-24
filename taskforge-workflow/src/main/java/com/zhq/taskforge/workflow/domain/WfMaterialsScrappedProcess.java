package com.zhq.taskforge.workflow.domain;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Data;

@Data
@TableName("pmhub_materials_scrapped_process")
public class WfMaterialsScrappedProcess {

    @TableId(type = IdType.ASSIGN_UUID)
    private String id;

    /** 0 审批中 / 1 通过 / 2 驳回 / 3 异常 */
    private String approved;

    private String materialId;

    @TableField(value = "instance_id", updateStrategy = FieldStrategy.IGNORED)
    private String instanceId;

    @TableField(value = "deployment_id", updateStrategy = FieldStrategy.IGNORED)
    private String deploymentId;

    @TableField(value = "definition_id", updateStrategy = FieldStrategy.IGNORED)
    private String definitionId;

    @TableField(value = "task_id", updateStrategy = FieldStrategy.IGNORED)
    private String taskId;

    private BigDecimal scrapQty;

    private String reason;

    /** 操作说明流水（R5） */
    private String remark;

    private String type;

    private String url;

    private String createdBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdTime;

    private String updatedBy;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedTime;
}
