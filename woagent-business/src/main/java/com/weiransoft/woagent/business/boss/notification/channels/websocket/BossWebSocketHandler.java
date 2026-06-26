package com.weiransoft.woagent.business.boss.notification.channels.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * WebSocket 事件处理器
 * 处理 WebSocket 连接和断开事件
 *
 * v3.0 改进：
 * - 集成会话管理器
 * - 支持消息缓存
 * - 记录连接日志
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
@Component
public class BossWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(BossWebSocketHandler.class);

    @Autowired
    private WebSocketSessionManager sessionManager;

    /**
     * 处理 WebSocket 连接事件
     *
     * @param event 连接事件
     */
    @EventListener
    public void handleWebSocketConnectListener(SessionConnectedEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();

        // 从请求头获取用户 ID（实际应用中应从认证信息中获取）
        String userId = headerAccessor.getFirstNativeHeader("userId");
        if (userId == null || userId.isEmpty()) {
            userId = "boss"; // 默认用户 ID
        }

        log.info("WebSocket 连接建立: sessionId={}, userId={}", sessionId, userId);

        // 注册会话
        // 注意：这里无法直接获取 WebSocketSession，需要在实际发送消息时注册
        // 此处仅记录连接事件
    }

    /**
     * 处理 WebSocket 断开事件
     *
     * @param event 断开事件
     */
    @EventListener
    public void handleWebSocketDisconnectListener(SessionDisconnectEvent event) {
        StompHeaderAccessor headerAccessor = StompHeaderAccessor.wrap(event.getMessage());
        String sessionId = headerAccessor.getSessionId();

        log.info("WebSocket 连接断开: sessionId={}", sessionId);

        // 注销会话
        if (sessionId != null) {
            sessionManager.unregisterSession(sessionId);
        }
    }
}
