package com.zhq.taskforge.web.controller.workflow;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.bo.WfModelBo;
import com.zhq.taskforge.workflow.domain.vo.WfModelVo;
import com.zhq.taskforge.workflow.service.IWfModelService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@RequestMapping("/workflow/model")
@Tag(name = "流程模型")
public class WfModelController {

    @Autowired
    private IWfModelService wfModelService;

    @GetMapping("/list")
    @Operation(summary = "分页查询模型")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_LIST + "')")
    public R<Page<WfModelVo>> list(@RequestParam(defaultValue = "1") Long pageNum,
                                   @RequestParam(defaultValue = "10") Long pageSize,
                                   WfModelBo query) {
        return R.ok(wfModelService.list(pageNum, pageSize, query));
    }

    @GetMapping("/{modelId}")
    @Operation(summary = "模型详情（含 XML）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_QUERY + "')")
    public R<WfModelVo> getInfo(@PathVariable String modelId) {
        return R.ok(wfModelService.getModel(modelId));
    }

    @PostMapping("/save")
    @Operation(summary = "保存模型（无 modelId 新建，有则更新 XML）")
    @Log(title = "流程模型", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_SAVE + "')")
    public R<String> save(@RequestBody WfModelBo bo) {
        return R.ok(wfModelService.save(bo));
    }

    @PostMapping("/deploy")
    @Operation(summary = "部署模型")
    @Log(title = "流程模型", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_DEPLOY + "')")
    public R<String> deploy(@RequestParam String modelId) {
        return R.ok(wfModelService.deploy(modelId));
    }

    @GetMapping("/export/{modelId}")
    @Operation(summary = "导出 BPMN XML")
    @Log(title = "流程模型", businessType = BusinessType.EXPORT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_EXPORT + "')")
    public void export(@PathVariable String modelId, HttpServletResponse response) throws IOException {
        WfModelVo vo = wfModelService.getModel(modelId);
        byte[] bytes = vo.getBpmnxml() == null ? new byte[0] : vo.getBpmnxml().getBytes(StandardCharsets.UTF_8);
        String fileName = URLEncoder.encode(vo.getModelKey() + ".bpmn20.xml", StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("application/xml;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename*=utf-8''" + fileName);
        response.setContentLength(bytes.length);
        response.getOutputStream().write(bytes);
    }

    @PostMapping("/import")
    @Operation(summary = "导入 BPMN XML（新建模型）")
    @Log(title = "流程模型", businessType = BusinessType.IMPORT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_IMPORT + "')")
    public R<String> importXml(@RequestParam("file") MultipartFile file,
                               @RequestParam String category,
                               @RequestParam(required = false) String modelName) throws IOException {
        WfModelBo bo = new WfModelBo();
        bo.setCategory(category);
        bo.setModelName(modelName);
        bo.setBpmnXml(new String(file.getBytes(), StandardCharsets.UTF_8));
        return R.ok(wfModelService.save(bo));
    }

    @DeleteMapping("/{modelIds}")
    @Operation(summary = "删除模型")
    @Log(title = "流程模型", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_MODEL_REMOVE + "')")
    public R<Void> remove(@PathVariable List<String> modelIds) {
        wfModelService.delete(modelIds);
        return R.ok();
    }
}
