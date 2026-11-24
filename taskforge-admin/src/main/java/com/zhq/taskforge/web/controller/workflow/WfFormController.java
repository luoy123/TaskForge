package com.zhq.taskforge.web.controller.workflow;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.WfForm;
import com.zhq.taskforge.workflow.service.IWfFormService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/workflow/form")
@Tag(name = "流程表单")
public class WfFormController {

    @Autowired
    private IWfFormService wfFormService;

    @GetMapping("/list")
    @Operation(summary = "分页查询表单")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_LIST + "')")
    public R<Page<WfForm>> list(@RequestParam(defaultValue = "1") Long pageNum,
                                @RequestParam(defaultValue = "10") Long pageSize,
                                WfForm query) {
        return R.ok(wfFormService.list(pageNum, pageSize, query));
    }

    @GetMapping("/{formId}")
    @Operation(summary = "表单详情（含 content）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_QUERY + "')")
    public R<WfForm> getInfo(@PathVariable Long formId) {
        return R.ok(wfFormService.getById(formId));
    }

    @PostMapping
    @Operation(summary = "新增表单")
    @Log(title = "流程表单", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_ADD + "')")
    public R<Void> add(@RequestBody WfForm form) {
        wfFormService.add(form);
        return R.ok();
    }

    @PutMapping
    @Operation(summary = "修改表单")
    @Log(title = "流程表单", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_EDIT + "')")
    public R<Void> edit(@RequestBody WfForm form) {
        wfFormService.edit(form);
        return R.ok();
    }

    @DeleteMapping("/{formIds}")
    @Operation(summary = "删除表单")
    @Log(title = "流程表单", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_FORM_REMOVE + "')")
    public R<Void> remove(@PathVariable List<Long> formIds) {
        wfFormService.delete(formIds);
        return R.ok();
    }
}
