package com.zhq.taskforge.workflow.service.impl;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.DelegationState;
import org.flowable.task.api.Task;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.bo.WfTaskBo;
import com.zhq.taskforge.workflow.domain.vo.WfTaskVo;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCopyMapper;
import com.zhq.taskforge.workflow.service.IWfCopyService;
import com.zhq.taskforge.workflow.service.IWfTaskService;
import com.zhq.taskforge.workflow.support.WfBizStatusSync;

/**
 * 用户任务办理。
 * <p>
 * 对照 pmhub：{@code WfTaskServiceImpl#complete / #claim / #transferTask / #delegateTask}。
 */
@Service
public class WfTaskServiceImpl extends FlowServiceFactory implements IWfTaskService {

    public static final String REJECT_REASON_PREFIX = "reject:";

    @Autowired
    private WfBizStatusSync wfBizStatusSync;

    @Autowired
    private IWfCopyService wfCopyService;

    @Autowired
    private WfCopyMapper wfCopyMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void complete(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        Map<String, Object> vars = taskBo.getVariables();
        boolean hasVars = vars != null && !vars.isEmpty();

        // 被委派人办完：任务回到 owner 手里，流程不往下走
        if (DelegationState.PENDING.equals(task.getDelegationState())) {
            if (hasVars) {
                taskService.resolveTask(task.getId(), vars);
            } else {
                taskService.resolveTask(task.getId());
            }
            return;
        }

        // 流程真正结束时的业务回写交给 GlobalProcessEndListener
        if (hasVars) {
            taskService.complete(task.getId(), vars);
        } else {
            taskService.complete(task.getId());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void reject(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        String processInstanceId = task.getProcessInstanceId();
        runtimeService.deleteProcessInstance(processInstanceId,
                REJECT_REASON_PREFIX + Objects.toString(taskBo.getComment(), ""));
        wfBizStatusSync.onRejected(processInstanceId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void startFirstTask(String processInstanceId, Map<String, Object> variables) {
        List<Task> tasks = taskService.createTaskQuery()
                .processInstanceId(processInstanceId).list();
        String initiator = variables == null ? null : (String) variables.get("initiator");
        for (Task task : tasks) {
            if (initiator != null && initiator.equals(task.getAssignee())) {
                taskService.complete(task.getId(), variables);
                return;
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void claim(WfTaskBo taskBo) {
        Task task = getTaskOrThrow(taskBo.getTaskId());
        String userId = currentUserId();
        if (task.getAssignee() != null) {
            if (userId.equals(task.getAssignee())) {
                return;
            }
            throw new ServiceException("任务已被其他人签收");
        }
        long candidate = taskService.createTaskQuery()
                .taskId(task.getId())
                .taskCandidateUser(userId)
                .count();
        if (candidate == 0) {
            throw new ServiceException("你不是这条任务的候选人");
        }
        taskService.claim(task.getId(), userId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void transfer(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        String target = checkTargetUser(taskBo.getUserId(), task);
        taskService.setOwner(task.getId(), currentUserId());
        taskService.setAssignee(task.getId(), target);
        wfCopyService.makeCopy(task, taskBo.getCopyUserIds());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delegate(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        if (DelegationState.PENDING.equals(task.getDelegationState())) {
            throw new ServiceException("任务正在委派中，不能再委派");
        }
        String target = checkTargetUser(taskBo.getUserId(), task);
        taskService.setOwner(task.getId(), currentUserId());
        taskService.delegateTask(task.getId(), target);
        wfCopyService.makeCopy(task, taskBo.getCopyUserIds());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void copy(WfTaskBo taskBo) {
        Task task = getMyTask(taskBo.getTaskId());
        if (taskBo.getCopyUserIds() == null || taskBo.getCopyUserIds().isEmpty()) {
            throw new ServiceException("请选择抄送人");
        }
        wfCopyService.makeCopy(task, taskBo.getCopyUserIds());
    }

    @Override
    public List<WfTaskVo> claimList() {
        List<Task> tasks = taskService.createTaskQuery()
                .taskCandidateUser(currentUserId())
                .orderByTaskCreateTime().desc()
                .list();
        return tasks.stream().map(task -> {
            WfTaskVo vo = new WfTaskVo();
            vo.setTaskId(task.getId());
            vo.setTaskName(task.getName());
            vo.setProcInsId(task.getProcessInstanceId());
            vo.setProcDefId(task.getProcessDefinitionId());
            ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                    .processInstanceId(task.getProcessInstanceId())
                    .singleResult();
            if (pi != null) {
                vo.setProcDefName(pi.getProcessDefinitionName());
                vo.setBusinessKey(pi.getBusinessKey());
            }
            vo.setCreateTime(task.getCreateTime());
            return vo;
        }).collect(Collectors.toList());
    }

    private Task getTaskOrThrow(String taskId) {
        if (!StringUtils.hasText(taskId)) {
            throw new ServiceException("任务ID不能为空");
        }
        Task task = taskService.createTaskQuery().taskId(taskId).singleResult();
        if (task == null) {
            throw new ServiceException("任务不存在");
        }
        return task;
    }

    private Task getMyTask(String taskId) {
        Task task = getTaskOrThrow(taskId);
        if (!currentUserId().equals(task.getAssignee())) {
            throw new ServiceException("用户不匹配");
        }
        return task;
    }

    private String checkTargetUser(String userId, Task task) {
        if (!StringUtils.hasText(userId)) {
            throw new ServiceException("请选择目标用户");
        }
        long id;
        try {
            id = Long.parseLong(userId);
        } catch (NumberFormatException e) {
            throw new ServiceException("用户ID格式不对");
        }
        if (wfCopyMapper.countUser(id) == 0) {
            throw new ServiceException("目标用户不存在");
        }
        if (userId.equals(task.getAssignee())) {
            throw new ServiceException("不能交给自己");
        }
        return userId;
    }

    private String currentUserId() {
        return String.valueOf(SecurityUtils.getUserId());
    }
}
