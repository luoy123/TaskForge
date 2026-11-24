package com.zhq.taskforge.web.controller.workflow;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.bo.WfTaskBo;
import com.zhq.taskforge.workflow.domain.vo.WfInstanceVo;
import com.zhq.taskforge.workflow.service.IWfInstanceService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/workflow/instance")
@Tag(name = "流程实例")
public class WfInstanceController {

    @Autowired
    private IWfInstanceService wfInstanceService;

    @GetMapping("/my")
    @Operation(summary = "我发起的流程")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_OWN_LIST + "')")
    public R<Page<WfInstanceVo>> my(@RequestParam(defaultValue = "1") Long pageNum,
                                    @RequestParam(defaultValue = "10") Long pageSize) {
        return R.ok(wfInstanceService.myList(pageNum, pageSize));
    }

    @GetMapping("/detail/{procInsId}")
    @Operation(summary = "实例详情")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_QUERY + "')")
    public R<WfInstanceVo> detail(@PathVariable String procInsId) {
        return R.ok(wfInstanceService.detail(procInsId));
    }

    /**
     * body: { "procInsId": "...", "comment": "取消原因" }
     */
    @PostMapping("/cancel")
    @Operation(summary = "发起人取消申请")
    @Log(title = "取消申请", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_CANCEL + "')")
    public R<Void> cancel(@RequestBody WfTaskBo bo) {
        wfInstanceService.cancel(bo.getProcInsId(), bo.getComment());
        return R.ok();
    }
}
