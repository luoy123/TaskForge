package com.zhq.taskforge.web.controller.workflow;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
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
import com.zhq.taskforge.workflow.domain.WfCopy;
import com.zhq.taskforge.workflow.domain.bo.WfTaskBo;
import com.zhq.taskforge.workflow.domain.vo.WfTaskVo;
import com.zhq.taskforge.workflow.service.IWfCopyService;
import com.zhq.taskforge.workflow.service.IWfProcessService;
import com.zhq.taskforge.workflow.service.IWfTaskService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

/**
 * 待办办理 + 业务侧启动审批入口。
 */
@RestController
@RequestMapping("/workflow/task")
@Tag(name = "流程任务")
public class WfTaskController {

    @Autowired
    private IWfTaskService wfTaskService;

    @Autowired
    private IWfProcessService wfProcessService;

    @Autowired
    private IWfCopyService wfCopyService;

    @PostMapping("/complete")
    @Operation(summary = "同意办理")
    @Log(title = "流程办理", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WORKFLOW_TASK_COMPLETE + "')")
    public R<Void> complete(@RequestBody WfTaskBo taskBo) {
        wfTaskService.complete(taskBo);
        return R.ok();
    }

    @PostMapping("/reject")
    @Operation(summary = "驳回")
    @Log(title = "流程驳回", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WORKFLOW_TASK_REJECT + "')")
    public R<Void> reject(@RequestBody WfTaskBo taskBo) {
        wfTaskService.reject(taskBo);
        return R.ok();
    }

    /** body: { "taskId": "..." } */
    @PostMapping("/claim")
    @Operation(summary = "签收")
    @Log(title = "流程签收", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_CLAIM + "')")
    public R<Void> claim(@RequestBody WfTaskBo taskBo) {
        wfTaskService.claim(taskBo);
        return R.ok();
    }

    /** body: { "taskId": "...", "userId": "2", "copyUserIds": [3] } */
    @PostMapping("/transfer")
    @Operation(summary = "转办")
    @Log(title = "流程转办", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_APPROVAL + "')")
    public R<Void> transfer(@RequestBody WfTaskBo taskBo) {
        wfTaskService.transfer(taskBo);
        return R.ok();
    }

    /** body: { "taskId": "...", "userId": "2" } */
    @PostMapping("/delegate")
    @Operation(summary = "委派")
    @Log(title = "流程委派", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_APPROVAL + "')")
    public R<Void> delegate(@RequestBody WfTaskBo taskBo) {
        wfTaskService.delegate(taskBo);
        return R.ok();
    }

    /** body: { "taskId": "...", "copyUserIds": [2, 3] } */
    @PostMapping("/copy")
    @Operation(summary = "抄送")
    @Log(title = "流程抄送", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_APPROVAL + "')")
    public R<Void> copy(@RequestBody WfTaskBo taskBo) {
        wfTaskService.copy(taskBo);
        return R.ok();
    }

    @GetMapping("/claimList")
    @Operation(summary = "待签任务")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_CLAIM_LIST + "')")
    public R<List<WfTaskVo>> claimList() {
        return R.ok(wfTaskService.claimList());
    }

    @GetMapping("/copyList")
    @Operation(summary = "抄送我的")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.WF_PROCESS_COPY_LIST + "')")
    public R<Page<WfCopy>> copyList(@RequestParam(defaultValue = "1") Long pageNum,
                                    @RequestParam(defaultValue = "10") Long pageSize,
                                    @RequestParam(required = false) String processName) {
        return R.ok(wfCopyService.myCopyList(pageNum, pageSize, processName));
    }

    /**
     * 启动任务审批。body: { "taskId": "...", "approver": "1" }
     */
    @PostMapping("/startTaskApprove")
    @Operation(summary = "启动任务审批")
    @Log(title = "任务审批", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_TASK_APPROVE + "')")
    public R<String> startTaskApprove(@RequestBody Map<String, String> body) {
        return R.ok(wfProcessService.startTaskApprove(body.get("taskId"), body.get("approver")));
    }

    @PostMapping("/startProjectApprove")
    @Operation(summary = "启动项目审批")
    @Log(title = "项目审批", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_APPROVE + "')")
    public R<String> startProjectApprove(@RequestBody Map<String, String> body) {
        return R.ok(wfProcessService.startProjectApprove(body.get("projectId"), body.get("approver")));
    }
}
