package com.zhq.taskforge.web.controller.project;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.zhq.taskforge.common.constants.PermissionConstants;
import com.zhq.taskforge.common.core.domain.R;
import com.zhq.taskforge.project.domain.vo.ProjectLogReqVO;
import com.zhq.taskforge.project.domain.vo.task.TaskLogVO;
import com.zhq.taskforge.project.service.IProjectLogService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/project/log")
@Tag(name = "项目动态")
public class ProjectLogController {

    @Autowired
    private IProjectLogService projectLogService;

    @PostMapping("/list")
    @Operation(summary = "项目动态列表")
    @PreAuthorize("hasAnyAuthority('" + PermissionConstants.PROJECT_LOG_LIST + "')")
    public R<IPage<TaskLogVO>> list(@RequestBody ProjectLogReqVO req) {
        return R.ok(projectLogService.list(req));
    }
}
