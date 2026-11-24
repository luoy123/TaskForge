package com.zhq.taskforge.web.controller.project;

import java.util.List;
import java.util.Map;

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

import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.project.domain.DocumentType;
import com.zhq.taskforge.project.domain.vo.DocumentTypeVO;
import com.zhq.taskforge.project.service.IDocumentTypeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/document/type")
@Tag(name = "文档类型")
public class DocumentTypeController {

    @Autowired
    private IDocumentTypeService documentTypeService;

    @GetMapping("/list")
    @Operation(summary = "文档类型树")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_TYPE_LIST + "')")
    public R<List<DocumentTypeVO>> list(@RequestParam(required = false) String typeName) {
        return R.ok(documentTypeService.tree(typeName));
    }

    @PostMapping
    @Operation(summary = "新增类型")
    @Log(title = "文档类型", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_TYPE_ADD + "')")
    public R<Void> add(@RequestBody DocumentType type) {
        documentTypeService.add(type);
        return R.ok();
    }

    @PutMapping
    @Operation(summary = "修改类型")
    @Log(title = "文档类型", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_TYPE_EDIT + "')")
    public R<Void> edit(@RequestBody DocumentType type) {
        documentTypeService.edit(type);
        return R.ok();
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "删除类型")
    @Log(title = "文档类型", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_TYPE_REMOVE + "')")
    public R<Void> remove(@PathVariable String id) {
        documentTypeService.remove(id);
        return R.ok();
    }

    /** 兼容 body: { id } */
    @DeleteMapping
    @Operation(summary = "删除类型（body）")
    @Log(title = "文档类型", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.DOCUMENT_TYPE_REMOVE + "')")
    public R<Void> removeBody(@RequestBody Map<String, String> body) {
        documentTypeService.remove(body == null ? null : body.get("id"));
        return R.ok();
    }
}
