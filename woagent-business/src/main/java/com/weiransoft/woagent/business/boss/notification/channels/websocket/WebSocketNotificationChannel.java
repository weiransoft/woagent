package com.weiransoft.woagent.business.boss.notification.channels.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.business.boss.notification.NotificationChannel;
import com.weiransoft.woagent.business.boss.notification.NotificationMessage;
import com.weiransoft.woagent.business.boss.notification.NotificationResult;
import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * WebSocket 通知渠道实现
 * 通过 WebSocket 实时推送通知到前端
 *
 * v3.0 改进：
 * - 集成会话管理器
 * - 支持消息缓存（断线时）
 * - 支持批量发送缓存消息（重连后）
 * - 完善异常处理
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
@Component
@Profile("!cli")
public class WebSocketNotificationChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(WebSocketNotificationChannel.class);

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    @Autowired
    private WebSocketSessionManager sessionManager;

    @Autowired
    private ObjectMapper objectMapper;

    @Value("${woagent.boss.communication.notification.websocket.enabled:true}")
    private boolean enabled;

    @Value("${woagent.boss.communication.notification.websocket.priority:1}")
    private int priority;

    @Value("${woagent.boss.communication.notification.websocket.min-priority:LOW}")
    private String minPriorityStr;

    /**
     * WebSocket 主题路径
     */
    private static final String TOPIC_BOSS = "/topic/boss";

    @Override
    public Mono<NotificationResult> send(NotificationMessage message) {
        long startTime = System.currentTimeMillis();

        return Mono.fromCallable(() -> {
            try {
                // 构建 WebSocket 消息
                Map<String, Object> wsMessage = buildWebSocketMessage(message);
                String jsonMessage = objectMapper.writeValueAsString(wsMessage);

                // 检查是否有在线会话
                int activeSessionCount = sessionManager.getActiveSessionCount();
                if (activeSessionCount == 0) {
                    log.warn("没有活跃的 WebSocket 会话，消息将被缓存: {}", message.getMessageId());
                    // 缓存消息（假设 boss 用户）
                    cacheMessageForOfflineUser("boss", jsonMessage);
                    return NotificationResult.success(
                            message.getMessageId(),
                            getChannelName(),
                            System.currentTimeMillis() - startTime
                    );
                }

                // 发送消息到主题
                messagingTemplate.convertAndSend(TOPIC_BOSS, wsMessage);

                log.info("WebSocket 通知发送成功: messageId={}, activeSessionCount={}",
                        message.getMessageId(), activeSessionCount);

                return NotificationResult.success(
                        message.getMessageId(),
                        getChannelName(),
                        System.currentTimeMillis() - startTime
                );

            } catch (Exception e) {
                log.error("WebSocket 通知发送失败: messageId={}", message.getMessageId(), e);
                return NotificationResult.failure(
                        message.getMessageId(),
                        getChannelName(),
                        "WEBSOCKET_SEND_ERROR",
                        e.getMessage()
                );
            }
        });
    }

    /**
     * 构建 WebSocket 消息
     *
     * @param message 通知消息
     * @return WebSocket 消息
     */
    private Map<String, Object> buildWebSocketMessage(NotificationMessage message) {
        Map<String, Object> wsMessage = new HashMap<>();
        wsMessage.put("messageId", message.getMessageId());
        wsMessage.put("type", message.getType().name());
        wsMessage.put("title", message.getTitle());
        wsMessage.put("content", message.getContent());
        wsMessage.put("priority", message.getPriority().name());
        wsMessage.put("timestamp", message.getTimestamp().toString());

        // agentId 和 taskId 通过反射或直接访问字段
        try {
            java.lang.reflect.Field agentIdField = NotificationMessage.class.getDeclaredField("agentId");
            agentIdField.setAccessible(true);
            Object agentId = agentIdField.get(message);
            if (agentId != null) {
                wsMessage.put("agentId", agentId);
            }

            java.lang.reflect.Field taskIdField = NotificationMessage.class.getDeclaredField("taskId");
            taskIdField.setAccessible(true);
            Object taskId = taskIdField.get(message);
            if (taskId != null) {
                wsMessage.put("taskId", taskId);
            }

            java.lang.reflect.Field dataField = NotificationMessage.class.getDeclaredField("data");
            dataField.setAccessible(true);
            Object data = dataField.get(message);
            wsMessage.put("data", data);
        } catch (Exception e) {
            log.error("获取消息字段失败", e);
        }

        return wsMessage;
    }

    /**
     * 为离线用户缓存消息（v3.0 新增）
     *
     * @param userId 用户 ID
     * @param message 消息内容
     */
    private void cacheMessageForOfflineUser(String userId, String message) {
        // 为用户的所有会话缓存消息（包括已断开的会话）
        // 实际应用中应该有用户到会话的映射
        // 这里简化处理，缓存到一个特殊的 sessionId
        String offlineSessionId = "offline:" + userId;
        sessionManager.cacheMessage(offlineSessionId, message);
        log.debug("为离线用户缓存消息: userId={}, message={}", userId, message);
    }

    /**
     * 发送缓存的消息（v3.0 新增）
     * 当用户重连时调用
     *
     * @param userId 用户 ID
     */
    public void sendCachedMessages(String userId) {
        String offlineSessionId = "offline:" + userId;
        List<WebSocketSessionManager.CachedMessage> cachedMessages =
                sessionManager.getCachedMessages(offlineSessionId);

        if (cachedMessages.isEmpty()) {
            return;
        }

        log.info("发送缓存消息: userId={}, count={}", userId, cachedMessages.size());

        for (WebSocketSessionManager.CachedMessage cachedMessage : cachedMessages) {
            try {
                messagingTemplate.convertAndSend(TOPIC_BOSS, cachedMessage.getContent());
            } catch (Exception e) {
                log.error("发送缓存消息失败: userId={}", userId, e);
            }
        }

        // 清除缓存
        sessionManager.clearCachedMessages(offlineSessionId);
    }

    @Override
    public String getChannelName() {
        return "websocket";
    }

    @Override
    public boolean isEnabled() {
        return enabled;
    }

    @Override
    public int getPriority() {
        return priority;
    }

    @Override
    public AgentMessage.MessagePriority getMinPriority() {
        try {
            return AgentMessage.MessagePriority.valueOf(minPriorityStr);
        } catch (IllegalArgumentException e) {
            log.warn("无效的最小优先级配置: {}, 使用默认值 LOW", minPriorityStr);
            return AgentMessage.MessagePriority.LOW;
        }
    }

    @Override
    public boolean healthCheck() {
        // 检查是否有活跃会话
        int activeSessionCount = sessionManager.getActiveSessionCount();
        boolean healthy = enabled && activeSessionCount >= 0; // 允许没有会话（用户未连接）

        log.debug("WebSocket 渠道健康检查: enabled={}, activeSessionCount={}, healthy={}",
                enabled, activeSessionCount, healthy);

        return healthy;
    }
}
