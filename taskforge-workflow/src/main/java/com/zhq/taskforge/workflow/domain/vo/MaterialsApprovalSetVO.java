package com.zhq.taskforge.workflow.domain.vo;

import lombok.Data;

@Data
public class MaterialsApprovalSetVO {

    private String materialsId;

    private String type;

    private String definitionId;

    private String deploymentId;

    private String processDefinitionKey;
}
