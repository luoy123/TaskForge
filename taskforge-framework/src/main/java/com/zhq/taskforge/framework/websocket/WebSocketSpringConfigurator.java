package com.zhq.taskforge.framework.websocket;

import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;

import jakarta.websocket.server.ServerEndpointConfig;

/**
 * @ServerEndpoint 实例不是 Spring 创建的，用 Configurator 从容器取 Bean。
 */
@Component
public class WebSocketSpringConfigurator extends ServerEndpointConfig.Configurator
        implements ApplicationContextAware {

    private static volatile ApplicationContext context;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        context = applicationContext;
    }

    @Override
    public <T> T getEndpointInstance(Class<T> endpointClass) {
        return context.getAutowireCapableBeanFactory().createBean(endpointClass);
    }

    public static <T> T getBean(Class<T> type) {
        return context.getBean(type);
    }
}
