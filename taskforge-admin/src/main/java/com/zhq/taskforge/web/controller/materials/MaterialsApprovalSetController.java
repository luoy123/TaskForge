package com.zhq.taskforge.web.controller.materials;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.dto.MaterialsApprovalSetDTO;
import com.zhq.taskforge.workflow.domain.vo.MaterialsApprovalSetVO;
import com.zhq.taskforge.workflow.service.IMaterialsApprovalSetService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/materials/approvalSet")
@Tag(name = "物料审批配置")
public class MaterialsApprovalSetController {

    @Autowired
    private IMaterialsApprovalSetService service;

    @PostMapping
    @Operation(summary = "保存/覆盖物料报废审批流配置")
    @Log(title = "物料审批配置", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_APPROVAL_SET + "')")
    public R<Void> save(@RequestBody MaterialsApprovalSetDTO dto) {
        service.save(dto);
        return R.ok();
    }

    @GetMapping("/{materialsId}")
    @Operation(summary = "查询配置")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_APPROVAL_SET + "')")
    public R<MaterialsApprovalSetVO> get(@PathVariable String materialsId) {
        return R.ok(service.getByMaterialsId(materialsId));
    }
}
