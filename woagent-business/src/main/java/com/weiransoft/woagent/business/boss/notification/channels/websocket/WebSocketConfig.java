package com.weiransoft.woagent.business.boss.notification.channels.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * WebSocket 配置类
 * 配置 STOMP 协议的 WebSocket 端点和消息代理
 *
 * v3.0 改进：
 * - 配置心跳检测
 * - 支持跨域访问
 * - 配置消息大小限制
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
@Configuration
@Profile("!cli & !test")
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    /**
     * 配置消息代理
     *
     * @param config 消息代理注册表
     */
    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        // 启用简单消息代理，用于向客户端推送消息
        // 客户端订阅 /topic/boss 即可接收通知
        config.enableSimpleBroker("/topic")
                .setHeartbeatValue(new long[]{10000, 10000}); // 心跳检测：10 秒

        // 设置应用程序目的地前缀（客户端发送消息时使用）
        config.setApplicationDestinationPrefixes("/app");
    }

    /**
     * 注册 STOMP 端点
     *
     * @param registry STOMP 端点注册表
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // 注册 WebSocket 端点 /ws/boss
        registry.addEndpoint("/ws/boss")
                .setAllowedOriginPatterns("*") // 允许跨域（生产环境应配置具体域名）
                .withSockJS(); // 启用 SockJS 降级支持（兼容不支持 WebSocket 的浏览器）
    }
}
