package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.core.context.Session;
import com.weiransoft.woagent.core.context.SessionManager;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 会话服务桥接
 * 精确映射到 SessionManager 接口
 *
 * 审计验证: SessionManager.java (woagent-core)
 * @since 1.0.0
 */
public class SessionBridge {

    private final SessionManager sessionManager;

    public SessionBridge(SessionManager sessionManager) {
        this.sessionManager = sessionManager;
    }

    /**
     * 默认构造函数（用于非 Spring 环境）
     */
    public SessionBridge() {
        this.sessionManager = null;
    }

    /**
     * CLI: 创建会话
     * 映射: SessionManager.createSession(String sessionId, String userId)
     *
     * @param sessionId 会话ID
     * @param userId 用户ID
     * @return 创建的会话 Mono
     */
    public Mono<Session> createSession(String sessionId, String userId) {
        if (sessionManager == null) {
            return Mono.error(new UnsupportedOperationException("SessionManager 未配置"));
        }
        return sessionManager.createSession(sessionId, userId);
    }

    /**
     * CLI: 获取会话
     * 映射: SessionManager.getSession(String sessionId)
     *
     * @param sessionId 会话ID
     * @return 会话 Mono
     */
    public Mono<Session> getSession(String sessionId) {
        if (sessionManager == null) {
            return Mono.empty();
        }
        return sessionManager.getSession(sessionId);
    }

    /**
     * CLI: 删除会话
     * 映射: SessionManager.removeSession(String sessionId)
     *
     * @param sessionId 会话ID
     * @return 是否删除成功 Mono
     */
    public Mono<Boolean> removeSession(String sessionId) {
        if (sessionManager == null) {
            return Mono.just(false);
        }
        return sessionManager.removeSession(sessionId);
    }

    /**
     * CLI: 列出所有会话
     * 映射: SessionManager.getAllSessions()
     *
     * @return 会话映射 Mono
     */
    public Mono<Map<String, Session>> listSessions() {
        if (sessionManager == null) {
            return Mono.just(Map.of());
        }
        return sessionManager.getAllSessions();
    }

    /**
     * CLI: 检查会话存在
     * 映射: SessionManager.exists(String sessionId)
     *
     * @param sessionId 会话ID
     * @return 是否存在 Mono
     */
    public Mono<Boolean> sessionExists(String sessionId) {
        if (sessionManager == null) {
            return Mono.just(false);
        }
        return sessionManager.exists(sessionId);
    }

    /**
     * 获取 SessionManager 实例
     *
     * @return SessionManager 实例
     */
    public SessionManager getSessionManager() {
        return sessionManager;
    }
}