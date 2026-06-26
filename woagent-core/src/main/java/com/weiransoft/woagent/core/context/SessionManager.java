package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 会话管理器
 */
@Component
public class SessionManager {

    private final Map<String, Session> sessions = new ConcurrentHashMap<>();

    /**
     * 创建会话
     * @param sessionId 会话 ID
     * @param userId 用户 ID
     * @return 会话
     */
    @Observe(
            eventType = ObserverEvent.EventType.AGENT_START,
            message = "创建会话：#sessionId",
            recordParameters = true,
            recordDuration = true
    )
    public Mono<Session> createSession(String sessionId, String userId) {
        Session session = new Session(sessionId, userId);
        sessions.put(sessionId, session);
        return Mono.just(session);
    }

    /**
     * 获取会话
     * @param sessionId 会话ID
     * @return 会话
     */
    public Mono<Session> getSession(String sessionId) {
        return Mono.justOrEmpty(sessions.get(sessionId));
    }

    /**
     * 删除会话
     * @param sessionId 会话 ID
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.AGENT_STOP,
            message = "删除会话：#sessionId",
            recordParameters = true,
            recordDuration = true
    )
    public Mono<Boolean> removeSession(String sessionId) {
        sessions.remove(sessionId);
        return Mono.just(true);
    }

    /**
     * 获取所有会话
     * @return 会话映射
     */
    public Mono<Map<String, Session>> getAllSessions() {
        return Mono.just(sessions);
    }

    /**
     * 检查会话是否存在
     * @param sessionId 会话ID
     * @return 是否存在
     */
    public Mono<Boolean> exists(String sessionId) {
        return Mono.just(sessions.containsKey(sessionId));
    }

    /**
     * 更新会话
     * @param session 会话
     * @return 是否成功
     */
    public Mono<Boolean> updateSession(Session session) {
        sessions.put(session.getSessionId(), session);
        return Mono.just(true);
    }

    /**
     * 获取用户的所有会话
     * @param userId 用户ID
     * @return 会话映射
     */
    public Mono<Map<String, Session>> getUserSessions(String userId) {
        Map<String, Session> userSessions = new ConcurrentHashMap<>();
        sessions.forEach((sessionId, session) -> {
            if (session.getUserId().equals(userId)) {
                userSessions.put(sessionId, session);
            }
        });
        return Mono.just(userSessions);
    }

    /**
     * 清理过期会话
     * @return 清理的会话数
     */
    public Mono<Integer> cleanupExpiredSessions() {
        int count = 0;
        long now = System.currentTimeMillis();
        for (Map.Entry<String, Session> entry : sessions.entrySet()) {
            Session session = entry.getValue();
            if (session.isExpired(now)) {
                sessions.remove(entry.getKey());
                count++;
            }
        }
        return Mono.just(count);
    }
}
