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
import com.zhq.taskforge.workflow.domain.WfCategory;
import com.zhq.taskforge.workflow.service.IWfCategoryService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController 
@RequestMapping ("/workflow/category")
@Tag(name = "流程分类")
public class WfCategoryController {
    @Autowired
    private IWfCategoryService wfCategoryService;

    @GetMapping("/list")
    @Operation(summary = "分页查询分类")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_LIST + "')")
    public R<Page<WfCategory>> list(@RequestParam(defaultValue = "1") Long pageNum,
                                    @RequestParam(defaultValue = "10") Long pageSize,
                                    WfCategory query) {
        return R.ok(wfCategoryService.listPage(pageNum, pageSize, query));
    }

    @GetMapping("/listAll")
    @Operation(summary = "全部分类（下拉）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_LIST_ALL + "','"
            + PermissionConstants.WF_CATEGORY_LIST + "')")
    public R<List<WfCategory>> listAll() {
        return R.ok(wfCategoryService.listAll());
    }

    @GetMapping("/{categoryId}")
    @Operation(summary = "分类详情")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_QUERY + "')")
    public R<WfCategory> getInfo(@PathVariable Long categoryId) {
        return R.ok(wfCategoryService.getById(categoryId));
    }

    @PostMapping
    @Operation(summary = "新增分类")
    @Log(title = "流程分类", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_ADD + "')")
    public R<Void> add(@RequestBody WfCategory category) {
        wfCategoryService.insert(category);
        return R.ok();
    }

    @PutMapping
    @Operation(summary = "修改分类")
    @Log(title = "流程分类", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_EDIT + "')")
    public R<Void> edit(@RequestBody WfCategory category) {
        wfCategoryService.updateById(category);
        return R.ok();
    }

    @DeleteMapping("/{categoryIds}")
    @Operation(summary = "删除分类")
    @Log(title = "流程分类", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_CATEGORY_REMOVE + "')")
    public R<Void> remove(@PathVariable List<Long> categoryIds) {
        wfCategoryService.deleteById(categoryIds);
        return R.ok();
    }

}
