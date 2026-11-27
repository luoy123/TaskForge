package com.zhq.taskforge.framework.websocket;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.server.standard.ServerEndpointExporter;

@Configuration
public class WebSocketConfig {

    /**
     * 扫描 @ServerEndpoint 并注册到内嵌 Tomcat。
     * 测试环境无 ServerContainer 时关掉：taskforge.websocket.enabled=false
     */
    @Bean
    @ConditionalOnProperty(prefix = "taskforge.websocket", name = "enabled", havingValue = "true", matchIfMissing = true)
    public ServerEndpointExporter serverEndpointExporter() {
        return new ServerEndpointExporter();
    }
}
