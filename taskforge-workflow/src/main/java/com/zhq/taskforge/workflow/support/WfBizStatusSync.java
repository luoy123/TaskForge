package com.zhq.taskforge.workflow.support;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.enums.ProjectStatusEnum;
import com.zhq.taskforge.common.enums.ProjectTaskStatusEnum;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfTaskProcess;
import com.zhq.taskforge.workflow.mapper.WfTaskProcessMapper;
import com.zhq.taskforge.workflow.service.impl.WfProcessServiceImpl;

/**
 * 流程结果回写业务（pmhub_project_task_process + 任务 / 项目 status）。
 * <p>
 * 通过：流程走到结束事件时调用；驳回 / 取消：实例被删除时调用。
 * 找不到关联记录（比如直接用 /workflow/process/start 发起的流程）就什么都不做。
 */
@Component
public class WfBizStatusSync {

    public static final String APPROVED_PASS = "1";
    public static final String APPROVED_REJECT = "2";

    @Autowired
    private WfTaskProcessMapper wfTaskProcessMapper;

    public void onApproved(String processInstanceId) {
        WfTaskProcess process = finish(processInstanceId, APPROVED_PASS);
        if (process == null) {
            return;
        }
        if (WfProcessServiceImpl.TYPE_TASK.equals(process.getType())) {
            wfTaskProcessMapper.updateTaskStatus(process.getExtraId(), ProjectTaskStatusEnum.DOING.getStatus());
        } else if (WfProcessServiceImpl.TYPE_PROJECT.equals(process.getType())) {
            wfTaskProcessMapper.upateProjectStatus(process.getExtraId(), ProjectStatusEnum.DOING.getStatus());
        }
    }

    public void onRejected(String processInstanceId) {
        WfTaskProcess process = finish(processInstanceId, APPROVED_REJECT);
        if (process != null && WfProcessServiceImpl.TYPE_TASK.equals(process.getType())) {
            wfTaskProcessMapper.updateTaskStatus(process.getExtraId(), ProjectTaskStatusEnum.NO_STARTED.getStatus());
        }
    }

    private WfTaskProcess finish(String processInstanceId, String approved) {
        WfTaskProcess process = wfTaskProcessMapper.selectOne(new LambdaQueryWrapper<WfTaskProcess>()
                .eq(WfTaskProcess::getInstanceId, processInstanceId)
                .last("limit 1"));
        if (process == null) {
            return null;
        }
        process.setApproved(approved);
        process.setInstanceId(null);
        process.setUpdatedBy(String.valueOf(SecurityUtils.getUserId()));
        process.setUpdatedTime(LocalDateTime.now());
        wfTaskProcessMapper.updateById(process);
        return process;
    }
}
