package com.zhq.taskforge.workflow.service;

import com.zhq.taskforge.workflow.domain.bo.MaterialsScrapStartBo;

public interface IMaterialsScrapService {

    String start(MaterialsScrapStartBo bo);

    /** 有审批中报废时，禁止改库存相关字段 */
    void assertCanEditStock(String materialsId);
}
