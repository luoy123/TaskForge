package com.zhq.taskforge.workflow.support;

import java.time.LocalDateTime;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhq.taskforge.common.enums.ProjectStatusEnum;
import com.zhq.taskforge.common.enums.ProjectTaskStatusEnum;
import com.zhq.taskforge.common.utils.SecurityUtils;
import com.zhq.taskforge.oa.domain.SiteMessage;
import com.zhq.taskforge.oa.service.MessageSender;
import com.zhq.taskforge.workflow.domain.WfMaterialsScrappedProcess;
import com.zhq.taskforge.workflow.domain.WfTaskProcess;
import com.zhq.taskforge.workflow.mapper.WfMaterialsScrappedProcessMapper;
import com.zhq.taskforge.workflow.mapper.WfTaskProcessMapper;
import com.zhq.taskforge.workflow.service.impl.MaterialsScrapServiceImpl;
import com.zhq.taskforge.workflow.service.impl.WfProcessServiceImpl;

import lombok.extern.slf4j.Slf4j;

/**
 * 流程结果回写业务：任务/项目审批 + 物料报废。
 * <p>
 * 通过：流程走到结束事件时调用；驳回 / 取消：实例被删除时调用。
 */
@Component
@Slf4j
public class WfBizStatusSync {

    public static final String APPROVED_PASS = "1";
    public static final String APPROVED_REJECT = "2";

    @Autowired
    private WfTaskProcessMapper wfTaskProcessMapper;

    @Autowired
    private WfMaterialsScrappedProcessMapper scrapMapper;

    @Autowired
    private MessageSender messageSender;

    public void onApproved(String processInstanceId) {
        if (finishScrap(processInstanceId, true)) {
            return;
        }
        WfTaskProcess process = finishTaskProcess(processInstanceId, APPROVED_PASS);
        if (process == null) {
            return;
        }
        if (WfProcessServiceImpl.TYPE_TASK.equals(process.getType())) {
            wfTaskProcessMapper.updateTaskStatus(process.getExtraId(), ProjectTaskStatusEnum.DOING.getStatus());
        } else if (WfProcessServiceImpl.TYPE_PROJECT.equals(process.getType())) {
            wfTaskProcessMapper.upateProjectStatus(process.getExtraId(), ProjectStatusEnum.DOING.getStatus());
        }
        notifyInitiator(process, processInstanceId, true);
    }

    public void onRejected(String processInstanceId) {
        if (finishScrap(processInstanceId, false)) {
            return;
        }
        WfTaskProcess process = finishTaskProcess(processInstanceId, APPROVED_REJECT);
        if (process != null && WfProcessServiceImpl.TYPE_TASK.equals(process.getType())) {
            wfTaskProcessMapper.updateTaskStatus(process.getExtraId(), ProjectTaskStatusEnum.NO_STARTED.getStatus());
        }
        if (process != null) {
            notifyInitiator(process, processInstanceId, false);
        }
    }

    /**
     * 给发起人发站内信。createdBy 存的是 userId 字符串。
     */
    private void notifyInitiator(WfTaskProcess process, String processInstanceId, boolean passed) {
        if (process == null || !StringUtils.hasText(process.getCreatedBy())) {
            return;
        }
        Long uid;
        try {
            uid = Long.parseLong(process.getCreatedBy());
        } catch (NumberFormatException e) {
            log.warn("审批消息跳过：createdBy 不是 userId, value={}", process.getCreatedBy());
            return;
        }
        String biz = passed ? SiteMessage.BIZ_APPROVE_PASS : SiteMessage.BIZ_APPROVE_REJECT;
        String title = passed ? "审批通过" : "审批驳回";
        String content = title + "，业务类型=" + process.getType() + "，业务id=" + process.getExtraId();
        String bizId = StringUtils.hasText(processInstanceId) ? processInstanceId : process.getExtraId();
        messageSender.send(uid, title, content, biz, bizId);
    }

    /**
     * @return true 表示本实例是物料报废，已处理完
     */
    private boolean finishScrap(String processInstanceId, boolean pass) {
        WfMaterialsScrappedProcess scrap = scrapMapper.selectOne(new LambdaQueryWrapper<WfMaterialsScrappedProcess>()
                .eq(WfMaterialsScrappedProcess::getInstanceId, processInstanceId)
                .last("limit 1"));
        if (scrap == null) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        String user = String.valueOf(SecurityUtils.getUserId());
        if (pass) {
            int rows = scrapMapper.decreaseStock(scrap.getMaterialId(), scrap.getScrapQty(),
                    SecurityUtils.getUsername());
            if (rows == 0) {
                // 不抛异常：PROCESS_COMPLETED 监听 isFailOnException=true，抛出会回滚，异常态落不了库
                scrap.setApproved(MaterialsScrapServiceImpl.APPROVED_ERROR);
                scrap.setRemark(appendRemark(scrap.getRemark(), now + " 通过失败：库存不足，未扣减，已标记异常"));
            } else {
                scrap.setApproved(MaterialsScrapServiceImpl.APPROVED_PASS);
                scrap.setRemark(appendRemark(scrap.getRemark(), now + " 审批通过，扣减库存 " + scrap.getScrapQty()));
            }
        } else {
            scrap.setApproved(MaterialsScrapServiceImpl.APPROVED_REJECT);
            scrap.setRemark(appendRemark(scrap.getRemark(), now + " 审批驳回，库存不变"));
        }
        scrap.setInstanceId(null);
        scrap.setUpdatedBy(user);
        scrap.setUpdatedTime(now);
        scrapMapper.updateById(scrap);
        return true;
    }

    private WfTaskProcess finishTaskProcess(String processInstanceId, String approved) {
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

    private static String appendRemark(String old, String line) {
        if (old == null || old.isBlank()) {
            return line;
        }
        return old + "\n" + line;
    }
}
