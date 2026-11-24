package com.zhq.taskforge.workflow.listener;

import org.flowable.common.engine.api.delegate.event.FlowableEngineEntityEvent;
import org.flowable.engine.delegate.event.AbstractFlowableEngineEventListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import com.zhq.taskforge.workflow.support.WfBizStatusSync;

/**
 * 流程走到结束事件时回写业务。驳回 / 取消是删除实例，不会进这里。
 * <p>
 * 对照 pmhub：{@code GlobalProcessEndListener}。
 */
@Component
public class GlobalProcessEndListener extends AbstractFlowableEngineEventListener {

    @Autowired
    private WfBizStatusSync wfBizStatusSync;

    @Override
    protected void processCompleted(FlowableEngineEntityEvent event) {
        wfBizStatusSync.onApproved(event.getProcessInstanceId());
    }

    /** 回写失败要让整个 complete 回滚；默认 false 会吞掉异常 */
    @Override
    public boolean isFailOnException() {
        return true;
    }
}
