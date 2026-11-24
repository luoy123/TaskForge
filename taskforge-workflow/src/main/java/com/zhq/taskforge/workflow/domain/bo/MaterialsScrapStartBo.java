package com.zhq.taskforge.workflow.domain.bo;

import java.math.BigDecimal;

import lombok.Data;

@Data
public class MaterialsScrapStartBo {

    private String materialsId;

    private BigDecimal quantity;

    private String reason;

    /** 审批人用户 id 字符串（复用 task_approve 的 approver 变量） */
    private String approver;
}
