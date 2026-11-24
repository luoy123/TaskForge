package com.zhq.taskforge.workflow.service;

import com.zhq.taskforge.workflow.domain.dto.MaterialsApprovalSetDTO;
import com.zhq.taskforge.workflow.domain.vo.MaterialsApprovalSetVO;

public interface IMaterialsApprovalSetService {

    void save(MaterialsApprovalSetDTO dto);

    MaterialsApprovalSetVO getByMaterialsId(String materialsId);
}
