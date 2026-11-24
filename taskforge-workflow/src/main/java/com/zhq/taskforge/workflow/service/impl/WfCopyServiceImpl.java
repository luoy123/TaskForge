package com.zhq.taskforge.workflow.service.impl;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.List;

import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.engine.repository.Deployment;
import org.flowable.task.api.Task;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhq.taskforge.common.exception.ServiceException;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.workflow.domain.WfCopy;
import com.zhq.taskforge.workflow.factory.FlowServiceFactory;
import com.zhq.taskforge.workflow.mapper.WfCopyMapper;
import com.zhq.taskforge.workflow.service.IWfCopyService;

/**
 * 流程抄送。
 * <p>
 * 对照 pmhub：{@code WfCopyServiceImpl#makeCopy / #selectPageList}。
 */
@Service
public class WfCopyServiceImpl extends FlowServiceFactory implements IWfCopyService {

    @Autowired
    private WfCopyMapper wfCopyMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void makeCopy(Task task, List<Long> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return;
        }
        HistoricProcessInstance hi = historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(task.getProcessInstanceId())
                .singleResult();
        Deployment deployment = repositoryService.createDeploymentQuery()
                .deploymentId(hi.getDeploymentId())
                .singleResult();
        Long originatorId = SecurityUtils.getUserId();
        String originatorName = wfCopyMapper.selectNickName(originatorId);
        String username = SecurityUtils.getUsername();
        LocalDateTime now = LocalDateTime.now();

        for (Long userId : new LinkedHashSet<>(userIds)) {
            if (wfCopyMapper.countUser(userId) == 0) {
                throw new ServiceException("抄送人不存在：" + userId);
            }
            WfCopy copy = new WfCopy();
            copy.setTitle(hi.getProcessDefinitionName() + "-" + task.getName());
            copy.setProcessId(hi.getProcessDefinitionId());
            copy.setProcessName(hi.getProcessDefinitionName());
            copy.setCategoryId(deployment == null ? null : deployment.getCategory());
            copy.setDeploymentId(hi.getDeploymentId());
            copy.setInstanceId(hi.getId());
            copy.setTaskId(task.getId());
            copy.setUserId(userId);
            copy.setOriginatorId(originatorId);
            copy.setOriginatorName(originatorName);
            copy.setCreateBy(username);
            copy.setCreateTime(now);
            wfCopyMapper.insert(copy);
        }
    }

    @Override
    public Page<WfCopy> myCopyList(Long pageNum, Long pageSize, String processName) {
        LambdaQueryWrapper<WfCopy> qw = new LambdaQueryWrapper<WfCopy>()
                .eq(WfCopy::getUserId, SecurityUtils.getUserId())
                .like(StringUtils.hasText(processName), WfCopy::getProcessName, processName)
                .orderByDesc(WfCopy::getCreateTime);
        return wfCopyMapper.selectPage(new Page<>(pageNum, pageSize), qw);
    }
}
