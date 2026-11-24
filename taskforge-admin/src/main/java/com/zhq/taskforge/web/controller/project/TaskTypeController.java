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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.annotation.Log;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.common.enums.BusinessType;
import com.zhq.taskforge.project.domain.TaskType;
import com.zhq.taskforge.project.service.ITaskTypeService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/project/taskType")
@Tag(name = "任务类型")
public class TaskTypeController {

    @Autowired
    private ITaskTypeService taskTypeService;

    @GetMapping("/list")
    @Operation(summary = "分页查询任务类型")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_TASK_TYPE_LIST + "','"
            + PermissionConstants.PROJECT_TASK_LIST + "')")
    public R<Page<TaskType>> list(@RequestParam(defaultValue = "1") Long pageNum,
            @RequestParam(defaultValue = "10") Long pageSize,
            @RequestParam(required = false) String typeName) {
        return R.ok(taskTypeService.list(pageNum, pageSize, typeName));
    }

    @GetMapping("/listAll")
    @Operation(summary = "全部任务类型（下拉）")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_TASK_TYPE_LIST + "','"
            + PermissionConstants.PROJECT_TASK_LIST + "')")
    public R<List<TaskType>> listAll() {
        return R.ok(taskTypeService.listAll());
    }

    @PostMapping
    @Operation(summary = "新增任务类型")
    @Log(title = "任务类型", businessType = BusinessType.INSERT)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_TASK_TYPE_ADD + "','"
            + PermissionConstants.PROJECT_TASK_EDIT + "')")
    public R<Void> add(@RequestBody TaskType type) {
        taskTypeService.add(type);
        return R.ok();
    }

    @PutMapping
    @Operation(summary = "修改任务类型")
    @Log(title = "任务类型", businessType = BusinessType.UPDATE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_TASK_TYPE_EDIT + "','"
            + PermissionConstants.PROJECT_TASK_EDIT + "')")
    public R<Void> edit(@RequestBody TaskType type) {
        taskTypeService.edit(type);
        return R.ok();
    }

    @DeleteMapping("/{ids}")
    @Operation(summary = "删除任务类型")
    @Log(title = "任务类型", businessType = BusinessType.DELETE)
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_TASK_TYPE_REMOVE + "','"
            + PermissionConstants.PROJECT_TASK_EDIT + "')")
    public R<Void> remove(@PathVariable List<String> ids) {
        taskTypeService.delete(ids);
        return R.ok();
    }
}
