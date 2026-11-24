package com.zhq.taskforge.web.controller.project;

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
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.project.domain.DocumentData;
import com.zhq.taskforge.project.domain.vo.DocumentDataQueryVO;
import com.zhq.taskforge.project.domain.vo.DocumentDataVO;
import com.zhq.taskforge.project.service.IDocumentDataService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/document/data")
@Tag(name = "文档记录")
public class DocumentDataController {

    @Autowired
    private IDocumentDataService documentDataService;

    @PostMapping("/list")
    @Operation(summary = "文档分页列表")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_DATA_LIST + "')")
    public R<Page<DocumentDataVO>> list(@RequestBody DocumentDataQueryVO query) {
        return R.ok(documentDataService.list(query));
    }

    @GetMapping("/{id}")
    @Operation(summary = "文档详情")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_DATA_LIST + "')")
    public R<DocumentDataVO> detail(@PathVariable String id) {
        return R.ok(documentDataService.detail(id));
    }

    @PostMapping
    @Operation(summary = "新增文档")
    @Log(title = "文档记录", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_DATA_ADD + "')")
    public R<Void> add(@RequestBody DocumentData data) {
        documentDataService.add(data);
        return R.ok();
    }

    @PutMapping
    @Operation(summary = "修改文档")
    @Log(title = "文档记录", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_DATA_EDIT + "')")
    public R<Void> edit(@RequestBody DocumentData data) {
        documentDataService.edit(data);
        return R.ok();
    }

    @DeleteMapping("/{ids}")
    @Operation(summary = "软删文档")
    @Log(title = "文档记录", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_DATA_REMOVE + "')")
    public R<Void> remove(@PathVariable List<String> ids) {
        documentDataService.remove(ids);
        return R.ok();
    }
}
