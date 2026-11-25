package com.zhq.taskforge.workflow.listener;

import org.flowable.common.engine.api.delegate.event.FlowableEngineEntityEvent;
import org.flowable.engine.delegate.event.AbstractFlowableEngineEventListener;
import org.flowable.task.api.Task;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.service.MessageSender;

import lombok.extern.slf4j.Slf4j;

/**
 * 任务节点分配办理人时通知当前审批人（涵盖发起、流转到下一级、转办、委派、签收）。
 * <p>
 * 对照 pmhub：{@code GlobalTaskAssigneeListener}。
 */
@Component
@Slf4j
public class GlobalTaskAssignedListener extends AbstractFlowableEngineEventListener {

    @Autowired
    private MessageSender messageSender;

    @Override
    protected void taskAssigned(FlowableEngineEntityEvent event) {
        if (!(event.getEntity() instanceof Task task)) {
            return;
        }
        String assignee = task.getAssignee();
        if (!StringUtils.hasText(assignee)) {
            return;
        }
        Long uid;
        try {
            uid = Long.parseLong(assignee.trim());
        } catch (NumberFormatException e) {
            log.warn("待办审批消息跳过：assignee 不是 userId, taskId={}, assignee={}", task.getId(), assignee);
            return;
        }
        // 发起人首节点自办 / 当前操作人把自己指给自己：不刷自己的收件箱
        try {
            Long current = SecurityUtils.getUserId();
            if (current != null && current.equals(uid)) {
                return;
            }
        } catch (Exception ignored) {
            // 无登录上下文（异步等）时照常通知
        }
        String taskName = StringUtils.hasText(task.getName()) ? task.getName() : "待办审批";
        String processInstanceId = task.getProcessInstanceId();
        String bizId = StringUtils.hasText(processInstanceId) ? processInstanceId : task.getId();
        String content = "您有新的待办审批节点：" + taskName + "，流程实例id=" + bizId;
        try {
            messageSender.send(uid, "待办审批提醒", content, SiteMessage.BIZ_APPROVE_TODO, bizId);
        } catch (Exception e) {
            // 通知失败仅记日志，绝不拖垮审批流转主事务
            log.warn("发送待办审批提醒失败 taskId={}, assignee={}, err={}", task.getId(), assignee, e.getMessage());
        }
    }

    @Override
    public boolean isFailOnException() {
        return false;
    }
}
