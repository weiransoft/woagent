package com.weiransoft.woagent.business.boss.notification.channels.websocket;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketSession;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * WebSocket 会话管理器
 * 管理所有 WebSocket 连接会话和消息缓存
 *
 * v3.0 新增：
 * - 会话生命周期管理
 * - 消息缓存（断线重连后可接收）
 * - 会话健康检查
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
@Component
public class WebSocketSessionManager {

    private static final Logger log = LoggerFactory.getLogger(WebSocketSessionManager.class);

    /**
     * 活跃会话存储
     * Key: sessionId, Value: WebSocketSession
     */
    private final Map<String, WebSocketSession> activeSessions = new ConcurrentHashMap<>();

    /**
     * 用户会话映射
     * Key: userId, Value: Set<sessionId>
     * 一个用户可能有多个会话（多设备登录）
     */
    private final Map<String, Set<String>> userSessions = new ConcurrentHashMap<>();

    /**
     * 消息缓存（v3.0 新增）
     * 为断线的会话缓存消息，重连后可接收
     * Key: sessionId, Value: 消息列表
     */
    private final Cache<String, List<CachedMessage>> messageCache = Caffeine.newBuilder()
            .maximumSize(1000)
            .expireAfterWrite(Duration.ofHours(1)) // 缓存 1 小时
            .build();

    /**
     * 会话元数据
     * Key: sessionId, Value: SessionMetadata
     */
    private final Map<String, SessionMetadata> sessionMetadata = new ConcurrentHashMap<>();

    /**
     * 注册会话
     *
     * @param session WebSocket 会话
     * @param userId 用户 ID
     */
    public void registerSession(WebSocketSession session, String userId) {
        String sessionId = session.getId();

        activeSessions.put(sessionId, session);
        userSessions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(sessionId);

        SessionMetadata metadata = new SessionMetadata(userId, Instant.now());
        sessionMetadata.put(sessionId, metadata);

        log.info("注册 WebSocket 会话: sessionId={}, userId={}", sessionId, userId);
    }

    /**
     * 注销会话
     *
     * @param sessionId 会话 ID
     */
    public void unregisterSession(String sessionId) {
        activeSessions.remove(sessionId);
        SessionMetadata metadata = sessionMetadata.remove(sessionId);

        if (metadata != null) {
            String userId = metadata.getUserId();
            Set<String> sessions = userSessions.get(userId);
            if (sessions != null) {
                sessions.remove(sessionId);
                if (sessions.isEmpty()) {
                    userSessions.remove(userId);
                }
            }
        }

        log.info("注销 WebSocket 会话: sessionId={}", sessionId);
    }

    /**
     * 获取会话
     *
     * @param sessionId 会话 ID
     * @return WebSocket 会话
     */
    public WebSocketSession getSession(String sessionId) {
        return activeSessions.get(sessionId);
    }

    /**
     * 获取用户的所有会话
     *
     * @param userId 用户 ID
     * @return 会话列表
     */
    public List<WebSocketSession> getUserSessions(String userId) {
        Set<String> sessionIds = userSessions.get(userId);
        if (sessionIds == null || sessionIds.isEmpty()) {
            return Collections.emptyList();
        }

        List<WebSocketSession> sessions = new ArrayList<>();
        for (String sessionId : sessionIds) {
            WebSocketSession session = activeSessions.get(sessionId);
            if (session != null && session.isOpen()) {
                sessions.add(session);
            }
        }
        return sessions;
    }

    /**
     * 获取所有活跃会话
     *
     * @return 活跃会话列表
     */
    public List<WebSocketSession> getAllActiveSessions() {
        return new ArrayList<>(activeSessions.values());
    }

    /**
     * 检查会话是否存在
     *
     * @param sessionId 会话 ID
     * @return 是否存在
     */
    public boolean hasSession(String sessionId) {
        return activeSessions.containsKey(sessionId);
    }

    /**
     * 检查用户是否在线
     *
     * @param userId 用户 ID
     * @return 是否在线
     */
    public boolean isUserOnline(String userId) {
        Set<String> sessionIds = userSessions.get(userId);
        return sessionIds != null && !sessionIds.isEmpty();
    }

    /**
     * 获取活跃会话数量
     *
     * @return 会话数量
     */
    public int getActiveSessionCount() {
        return activeSessions.size();
    }

    /**
     * 获取在线用户数量
     *
     * @return 用户数量
     */
    public int getOnlineUserCount() {
        return userSessions.size();
    }

    /**
     * 缓存消息（v3.0 新增）
     * 当会话断线时，缓存消息以便重连后接收
     *
     * @param sessionId 会话 ID
     * @param message 消息内容
     */
    public void cacheMessage(String sessionId, String message) {
        List<CachedMessage> messages = messageCache.get(sessionId, k -> new ArrayList<>());
        if (messages != null) {
            messages.add(new CachedMessage(message, Instant.now()));
            log.debug("缓存消息: sessionId={}, message={}", sessionId, message);
        }
    }

    /**
     * 获取缓存的消息（v3.0 新增）
     * 重连后获取缓存的消息
     *
     * @param sessionId 会话 ID
     * @return 缓存的消息列表
     */
    public List<CachedMessage> getCachedMessages(String sessionId) {
        List<CachedMessage> messages = messageCache.getIfPresent(sessionId);
        if (messages != null) {
            log.info("获取缓存消息: sessionId={}, count={}", sessionId, messages.size());
            return new ArrayList<>(messages);
        }
        return Collections.emptyList();
    }

    /**
     * 清除缓存的消息（v3.0 新增）
     *
     * @param sessionId 会话 ID
     */
    public void clearCachedMessages(String sessionId) {
        messageCache.invalidate(sessionId);
        log.debug("清除缓存消息: sessionId={}", sessionId);
    }

    /**
     * 会话元数据
     */
    public static class SessionMetadata {
        private final String userId;
        private final Instant connectedAt;
        private Instant lastHeartbeat;

        public SessionMetadata(String userId, Instant connectedAt) {
            this.userId = userId;
            this.connectedAt = connectedAt;
            this.lastHeartbeat = connectedAt;
        }

        public String getUserId() {
            return userId;
        }

        public Instant getConnectedAt() {
            return connectedAt;
        }

        public Instant getLastHeartbeat() {
            return lastHeartbeat;
        }

        public void updateHeartbeat() {
            this.lastHeartbeat = Instant.now();
        }
    }

    /**
     * 缓存消息（v3.0 新增）
     */
    public static class CachedMessage {
        private final String content;
        private final Instant timestamp;

        public CachedMessage(String content, Instant timestamp) {
            this.content = content;
            this.timestamp = timestamp;
        }

        public String getContent() {
            return content;
        }

        public Instant getTimestamp() {
            return timestamp;
        }
    }
}
