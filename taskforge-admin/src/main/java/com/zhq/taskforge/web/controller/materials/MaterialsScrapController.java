package com.zhq.taskforge.web.controller.materials;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.bo.MaterialsScrapStartBo;
import com.zhq.taskforge.workflow.service.IMaterialsScrapService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/materials/scrap")
@Tag(name = "物料报废")
public class MaterialsScrapController {

    @Autowired
    private IMaterialsScrapService scrapService;

    @PostMapping("/start")
    @Operation(summary = "发起报废审批")
    @Log(title = "物料报废", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.MATERIALS_SCRAP_START + "')")
    public R<String> start(@RequestBody MaterialsScrapStartBo bo) {
        return R.ok(scrapService.start(bo));
    }
}
