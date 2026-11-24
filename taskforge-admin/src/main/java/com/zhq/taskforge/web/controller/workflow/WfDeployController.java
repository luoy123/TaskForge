package com.zhq.taskforge.web.controller.workflow;

import java.util.List;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.workflow.domain.vo.WfDeployVo;
import com.zhq.taskforge.workflow.service.IWfDeployService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/workflow/deploy")
@Tag(name = "部署管理")
public class WfDeployController {

    @Autowired
    private IWfDeployService wfDeployService;

    @GetMapping("/list")
    @Operation(summary = "部署列表（所有版本）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_DEPLOY_LIST + "')")
    public R<Page<WfDeployVo>> list(@RequestParam(defaultValue = "1") Long pageNum,
                                    @RequestParam(defaultValue = "10") Long pageSize,
                                    @RequestParam(required = false) String processName) {
        return R.ok(wfDeployService.list(pageNum, pageSize, processName));
    }

    @GetMapping("/bpmnXml")
    @Operation(summary = "查看某个版本的 XML")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_DEPLOY_QUERY + "')")
    public R<String> bpmnXml(@RequestParam String definitionId) {
        return R.ok(wfDeployService.bpmnXml(definitionId));
    }

    @PutMapping("/changeState")
    @Operation(summary = "激活 / 挂起流程定义，state = active | suspended")
    @Log(title = "部署管理", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_DEPLOY_STATE + "')")
    public R<Void> changeState(@RequestParam String definitionId, @RequestParam String state) {
        wfDeployService.changeState(definitionId, state);
        return R.ok();
    }

    @DeleteMapping("/{deployIds}")
    @Operation(summary = "删除部署")
    @Log(title = "部署管理", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_DEPLOY_REMOVE + "')")
    public R<Void> remove(@PathVariable List<String> deployIds) {
        wfDeployService.delete(deployIds);
        return R.ok();
    }
}
