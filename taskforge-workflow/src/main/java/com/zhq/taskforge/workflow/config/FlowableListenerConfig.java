package com.zhq.taskforge.workflow.config;

import org.flowable.common.engine.api.delegate.event.FlowableEngineEventType;
import org.flowable.engine.RuntimeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;

import com.zhq.taskforge.workflow.listener.GlobalProcessEndListener;

import jakarta.annotation.PostConstruct;

/**
 * 注册 Flowable 全局事件监听（对照 pmhub FlowableListenerConfig）。
 */
@Configuration
public class FlowableListenerConfig {

    @Autowired
    private RuntimeService runtimeService;

    @Autowired
    private GlobalProcessEndListener globalProcessEndListener;

    @PostConstruct
    public void registerListeners() {
        runtimeService.addEventListener(globalProcessEndListener, FlowableEngineEventType.PROCESS_COMPLETED);
    }
}
