package com.zhq.taskforge.workflow.domain.dto;

import lombok.Data;

@Data
public class MaterialsApprovalSetDTO {

    /** 物料 id */
    private String materialsId;

    /** Flowable processDefinitionKey，如 task_approve */
    private String processDefinitionKey;
}
