package com.zhq.taskforge.workflow.service.impl;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.history.HistoricProcessInstanceQuery;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.task.api.Task;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfCancel;
import com.zhq.taskforge.workflow.domain.vo.WfInstanceVo;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCancelMapper;
import com.zhq.taskforge.workflow.mapper.WfTaskProcessMapper;
import com.zhq.taskforge.workflow.service.IWfInstanceService;
import com.zhq.taskforge.workflow.support.WfBizStatusSync;

/**
 * 流程实例。
 * <p>
 * 流程实例查询与终止服务实现。
 */
@Service
public class WfInstanceServiceImpl extends FlowServiceFactory implements IWfInstanceService {

    public static final String CANCEL_REASON_PREFIX = "cancel:";

    public static final String STATUS_RUNNING = "进行中";
    public static final String STATUS_FINISHED = "已完成";
    public static final String STATUS_REJECTED = "已驳回";
    public static final String STATUS_CANCELED = "已取消";

    @Autowired
    private WfCancelMapper wfCancelMapper;

    @Autowired
    private WfBizStatusSync wfBizStatusSync;

    @Autowired
    private WfTaskProcessMapper wfTaskProcessMapper;

    @Override
    public Page<WfInstanceVo> myList(Long pageNum, Long pageSize) {
        HistoricProcessInstanceQuery query = historyService.createHistoricProcessInstanceQuery()
                .startedBy(currentUserId())
                .orderByProcessInstanceStartTime().desc();
        Page<WfInstanceVo> page = new Page<>(pageNum, pageSize);
        long total = query.count();
        page.setTotal(total);
        if (total == 0) {
            return page;
        }
        int offset = (int) ((pageNum - 1) * pageSize);
        List<HistoricProcessInstance> list = query.listPage(offset, pageSize.intValue());
        Map<String, String> nameCache = new HashMap<>();
        page.setRecords(list.stream().map(hi -> toVo(hi, nameCache)).collect(Collectors.toList()));
        return page;
    }

    @Override
    public WfInstanceVo detail(String procInsId) {
        HistoricProcessInstance hi = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(procInsId)
                .singleResult();
        if (hi == null) {
            throw new ServiceException("流程实例不存在");
        }
        String userId = currentUserId();
        boolean involved = userId.equals(hi.getStartUserId())
                || SecurityUtils.isAdmin(SecurityUtils.getUserId())
                || historyService.createHistoricTaskInstanceQuery()
                        .processInstanceId(procInsId)
                        .taskAssignee(userId)
                        .count() > 0;
        if (!involved) {
            throw new ServiceException("无权查看该流程");
        }
        return toVo(hi, new HashMap<>());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void cancel(String procInsId, String reason) {
        if (!StringUtils.hasText(procInsId)) {
            throw new ServiceException("流程实例ID不能为空");
        }
        ProcessInstance pi = runtimeService.createProcessInstanceQuery()
                .processInstanceId(procInsId)
                .singleResult();
        if (pi == null) {
            throw new ServiceException("流程已结束或不存在，不能取消");
        }
        if (!currentUserId().equals(pi.getStartUserId())) {
            throw new ServiceException("只有发起人才能取消");
        }
        runtimeService.deleteProcessInstance(procInsId, CANCEL_REASON_PREFIX + Objects.toString(reason, ""));

        WfCancel cancel = new WfCancel();
        cancel.setInstId(procInsId);
        wfCancelMapper.insert(cancel);

        wfBizStatusSync.onRejected(procInsId);
    }

    private WfInstanceVo toVo(HistoricProcessInstance hi, Map<String, String> nameCache) {
        WfInstanceVo vo = new WfInstanceVo();
        vo.setProcInsId(hi.getId());
        vo.setProcDefId(hi.getProcessDefinitionId());
        vo.setProcDefName(hi.getProcessDefinitionName());
        vo.setProcDefVersion(hi.getProcessDefinitionVersion());
        vo.setDeploymentId(hi.getDeploymentId());
        vo.setBusinessKey(hi.getBusinessKey());
        vo.setStartUserId(hi.getStartUserId());
        vo.setStartTime(hi.getStartTime());
        vo.setEndTime(hi.getEndTime());
        vo.setDeleteReason(hi.getDeleteReason());
        if (hi.getEndTime() == null) {
            List<Task> tasks = taskService.createTaskQuery().processInstanceId(hi.getId()).list();
            vo.setCurrentNodeName(tasks.stream().map(Task::getName).distinct().collect(Collectors.joining(",")));
            List<String> assignees = tasks.stream().map(Task::getAssignee).filter(Objects::nonNull)
                    .distinct().collect(Collectors.toList());
            vo.setCurrentAssignee(String.join(",", assignees));
            vo.setCurrentAssigneeName(assignees.stream()
                    .map(id -> resolveAssigneeName(id, nameCache))
                    .collect(Collectors.joining(",")));
            vo.setStatus(STATUS_RUNNING);
        } else if (hi.getDeleteReason() == null) {
            vo.setStatus(STATUS_FINISHED);
        } else if (hi.getDeleteReason().startsWith(CANCEL_REASON_PREFIX)) {
            vo.setStatus(STATUS_CANCELED);
        } else {
            vo.setStatus(STATUS_REJECTED);
        }
        return vo;
    }

    private String resolveAssigneeName(String assignee, Map<String, String> cache) {
        if (assignee == null || assignee.isBlank()) {
            return "";
        }
        return cache.computeIfAbsent(assignee, key -> {
            try {
                String name = wfTaskProcessMapper.selectUserDisplayName(Long.valueOf(key.trim()));
                return (name != null && !name.isBlank()) ? name : key;
            } catch (NumberFormatException e) {
                return key;
            }
        });
    }

    private String currentUserId() {
        return String.valueOf(SecurityUtils.getUserId());
    }
}
