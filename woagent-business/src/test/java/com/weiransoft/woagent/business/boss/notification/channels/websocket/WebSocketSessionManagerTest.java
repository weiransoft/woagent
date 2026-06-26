package com.weiransoft.woagent.business.boss.notification.channels.websocket;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.web.socket.WebSocketSession;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * WebSocketSessionManager 单元测试
 *
 * 测试范围：
 * - 会话注册/注销
 * - 用户多设备支持
 * - 消息缓存机制
 * - 缓存消息获取和清除
 *
 * @author Test Engineer
 * @since 2026-04-03
 */
@DisplayName("WebSocket 会话管理器测试")
class WebSocketSessionManagerTest {

    private WebSocketSessionManager sessionManager;

    @Mock
    private WebSocketSession mockSession1;

    @Mock
    private WebSocketSession mockSession2;

    @Mock
    private WebSocketSession mockSession3;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        sessionManager = new WebSocketSessionManager();
    }

    @Test
    @DisplayName("测试会话注册 - 成功场景")
    void testRegisterSession_Success() {
        when(mockSession1.getId()).thenReturn("session-001");

        sessionManager.registerSession(mockSession1, "user-001");

        assertThat(sessionManager.hasSession("session-001")).isTrue();
        assertThat(sessionManager.getSession("session-001")).isEqualTo(mockSession1);
        assertThat(sessionManager.isUserOnline("user-001")).isTrue();
        assertThat(sessionManager.getActiveSessionCount()).isEqualTo(1);
        assertThat(sessionManager.getOnlineUserCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("测试会话注册 - 同一用户多个会话（多设备）")
    void testRegisterSession_MultipleDevices() {
        when(mockSession1.getId()).thenReturn("session-001");
        when(mockSession2.getId()).thenReturn("session-002");

        sessionManager.registerSession(mockSession1, "user-001");
        sessionManager.registerSession(mockSession2, "user-001");

        assertThat(sessionManager.getActiveSessionCount()).isEqualTo(2);
        assertThat(sessionManager.getOnlineUserCount()).isEqualTo(1);
        assertThat(sessionManager.isUserOnline("user-001")).isTrue();

        List<WebSocketSession> userSessions = sessionManager.getUserSessions("user-001");
        assertThat(userSessions).hasSize(2);
        assertThat(userSessions).containsExactlyInAnyOrder(mockSession1, mockSession2);
    }

    @Test
    @DisplayName("测试会话注册 - 多个用户")
    void testRegisterSession_MultipleUsers() {
        when(mockSession1.getId()).thenReturn("session-001");
        when(mockSession2.getId()).thenReturn("session-002");

        sessionManager.registerSession(mockSession1, "user-001");
        sessionManager.registerSession(mockSession2, "user-002");

        assertThat(sessionManager.getActiveSessionCount()).isEqualTo(2);
        assertThat(sessionManager.getOnlineUserCount()).isEqualTo(2);
        assertThat(sessionManager.isUserOnline("user-001")).isTrue();
        assertThat(sessionManager.isUserOnline("user-002")).isTrue();
    }

    @Test
    @DisplayName("测试会话注销 - 成功场景")
    void testUnregisterSession_Success() {
        when(mockSession1.getId()).thenReturn("session-001");
        sessionManager.registerSession(mockSession1, "user-001");

        sessionManager.unregisterSession("session-001");

        assertThat(sessionManager.hasSession("session-001")).isFalse();
        assertThat(sessionManager.getSession("session-001")).isNull();
        assertThat(sessionManager.isUserOnline("user-001")).isFalse();
        assertThat(sessionManager.getActiveSessionCount()).isEqualTo(0);
        assertThat(sessionManager.getOnlineUserCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("测试会话注销 - 多设备场景（注销一个会话）")
    void testUnregisterSession_MultipleDevices() {
        when(mockSession1.getId()).thenReturn("session-001");
        when(mockSession2.getId()).thenReturn("session-002");
        when(mockSession1.isOpen()).thenReturn(true);

        sessionManager.registerSession(mockSession1, "user-001");
        sessionManager.registerSession(mockSession2, "user-001");

        sessionManager.unregisterSession("session-002");

        assertThat(sessionManager.getActiveSessionCount()).isEqualTo(1);
        assertThat(sessionManager.getOnlineUserCount()).isEqualTo(1);
        assertThat(sessionManager.isUserOnline("user-001")).isTrue();

        List<WebSocketSession> userSessions = sessionManager.getUserSessions("user-001");
        assertThat(userSessions).hasSize(1);
        assertThat(userSessions).containsExactly(mockSession1);
    }

    @Test
    @DisplayName("测试会话注销 - 多设备场景（注销所有会话）")
    void testUnregisterSession_AllDevices() {
        when(mockSession1.getId()).thenReturn("session-001");
        when(mockSession2.getId()).thenReturn("session-002");

        sessionManager.registerSession(mockSession1, "user-001");
        sessionManager.registerSession(mockSession2, "user-001");

        sessionManager.unregisterSession("session-001");
        sessionManager.unregisterSession("session-002");

        assertThat(sessionManager.getActiveSessionCount()).isEqualTo(0);
        assertThat(sessionManager.getOnlineUserCount()).isEqualTo(0);
        assertThat(sessionManager.isUserOnline("user-001")).isFalse();
    }

    @Test
    @DisplayName("测试会话注销 - 不存在的会话")
    void testUnregisterSession_NotExists() {
        assertThatCode(() -> sessionManager.unregisterSession("non-existent"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("测试获取用户会话 - 用户不存在")
    void testGetUserSessions_UserNotExists() {
        List<WebSocketSession> sessions = sessionManager.getUserSessions("non-existent");

        assertThat(sessions).isEmpty();
    }

    @Test
    @DisplayName("测试获取用户会话 - 过滤已关闭的会话")
    void testGetUserSessions_FilterClosedSessions() {
        when(mockSession1.getId()).thenReturn("session-001");
        when(mockSession2.getId()).thenReturn("session-002");
        when(mockSession1.isOpen()).thenReturn(true);
        when(mockSession2.isOpen()).thenReturn(false);

        sessionManager.registerSession(mockSession1, "user-001");
        sessionManager.registerSession(mockSession2, "user-001");

        List<WebSocketSession> sessions = sessionManager.getUserSessions("user-001");

        assertThat(sessions).hasSize(1);
        assertThat(sessions).containsExactly(mockSession1);
    }

    @Test
    @DisplayName("测试获取所有活跃会话")
    void testGetAllActiveSessions() {
        when(mockSession1.getId()).thenReturn("session-001");
        when(mockSession2.getId()).thenReturn("session-002");
        when(mockSession3.getId()).thenReturn("session-003");

        sessionManager.registerSession(mockSession1, "user-001");
        sessionManager.registerSession(mockSession2, "user-002");
        sessionManager.registerSession(mockSession3, "user-001");

        List<WebSocketSession> sessions = sessionManager.getAllActiveSessions();

        assertThat(sessions).hasSize(3);
        assertThat(sessions).containsExactlyInAnyOrder(mockSession1, mockSession2, mockSession3);
    }

    @Test
    @DisplayName("测试消息缓存 - 单条消息")
    void testCacheMessage_Single() {
        sessionManager.cacheMessage("session-001", "测试消息");

        List<WebSocketSessionManager.CachedMessage> cachedMessages =
                sessionManager.getCachedMessages("session-001");

        assertThat(cachedMessages).hasSize(1);
        assertThat(cachedMessages.get(0).getContent()).isEqualTo("测试消息");
        assertThat(cachedMessages.get(0).getTimestamp()).isNotNull();
    }

    @Test
    @DisplayName("测试消息缓存 - 多条消息")
    void testCacheMessage_Multiple() {
        sessionManager.cacheMessage("session-001", "消息1");
        sessionManager.cacheMessage("session-001", "消息2");
        sessionManager.cacheMessage("session-001", "消息3");

        List<WebSocketSessionManager.CachedMessage> cachedMessages =
                sessionManager.getCachedMessages("session-001");

        assertThat(cachedMessages).hasSize(3);
        assertThat(cachedMessages.get(0).getContent()).isEqualTo("消息1");
        assertThat(cachedMessages.get(1).getContent()).isEqualTo("消息2");
        assertThat(cachedMessages.get(2).getContent()).isEqualTo("消息3");
    }

    @Test
    @DisplayName("测试消息缓存 - 不同会话独立缓存")
    void testCacheMessage_DifferentSessions() {
        sessionManager.cacheMessage("session-001", "会话1的消息");
        sessionManager.cacheMessage("session-002", "会话2的消息");

        List<WebSocketSessionManager.CachedMessage> session1Messages =
                sessionManager.getCachedMessages("session-001");
        List<WebSocketSessionManager.CachedMessage> session2Messages =
                sessionManager.getCachedMessages("session-002");

        assertThat(session1Messages).hasSize(1);
        assertThat(session1Messages.get(0).getContent()).isEqualTo("会话1的消息");

        assertThat(session2Messages).hasSize(1);
        assertThat(session2Messages.get(0).getContent()).isEqualTo("会话2的消息");
    }

    @Test
    @DisplayName("测试获取缓存消息 - 会话不存在")
    void testGetCachedMessages_SessionNotExists() {
        List<WebSocketSessionManager.CachedMessage> cachedMessages =
                sessionManager.getCachedMessages("non-existent");

        assertThat(cachedMessages).isEmpty();
    }

    @Test
    @DisplayName("测试清除缓存消息")
    void testClearCachedMessages() {
        sessionManager.cacheMessage("session-001", "消息1");
        sessionManager.cacheMessage("session-001", "消息2");

        sessionManager.clearCachedMessages("session-001");

        List<WebSocketSessionManager.CachedMessage> cachedMessages =
                sessionManager.getCachedMessages("session-001");
        assertThat(cachedMessages).isEmpty();
    }

    @Test
    @DisplayName("测试清除缓存消息 - 会话不存在")
    void testClearCachedMessages_SessionNotExists() {
        assertThatCode(() -> sessionManager.clearCachedMessages("non-existent"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("测试线程安全 - 并发注册会话")
    void testThreadSafety_ConcurrentRegistration() throws InterruptedException {
        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    WebSocketSession session = mock(WebSocketSession.class);
                    when(session.getId()).thenReturn("session-" + index);
                    sessionManager.registerSession(session, "user-" + (index % 5));
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(sessionManager.getActiveSessionCount()).isEqualTo(threadCount);
        assertThat(sessionManager.getOnlineUserCount()).isEqualTo(5);
    }

    @Test
    @DisplayName("测试线程安全 - 并发注册和注销")
    void testThreadSafety_ConcurrentRegisterAndUnregister() throws InterruptedException {
        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    WebSocketSession session = mock(WebSocketSession.class);
                    when(session.getId()).thenReturn("session-" + index);

                    sessionManager.registerSession(session, "user-" + index);

                    if (index % 2 == 0) {
                        sessionManager.unregisterSession("session-" + index);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        assertThat(sessionManager.getActiveSessionCount()).isEqualTo(threadCount / 2);
    }

    @Test
    @DisplayName("测试线程安全 - 并发缓存消息")
    void testThreadSafety_ConcurrentCacheMessage() throws InterruptedException {
        int threadCount = 50;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    sessionManager.cacheMessage("session-001", "消息-" + index);
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        List<WebSocketSessionManager.CachedMessage> cachedMessages =
                sessionManager.getCachedMessages("session-001");
        assertThat(cachedMessages).hasSize(threadCount);
    }

    @Test
    @DisplayName("测试 SessionMetadata 模型")
    void testSessionMetadataModel() {
        Instant now = Instant.now();
        WebSocketSessionManager.SessionMetadata metadata =
                new WebSocketSessionManager.SessionMetadata("user-001", now);

        assertThat(metadata.getUserId()).isEqualTo("user-001");
        assertThat(metadata.getConnectedAt()).isEqualTo(now);
        assertThat(metadata.getLastHeartbeat()).isEqualTo(now);

        metadata.updateHeartbeat();

        assertThat(metadata.getLastHeartbeat()).isAfter(now);
    }

    @Test
    @DisplayName("测试 CachedMessage 模型")
    void testCachedMessageModel() {
        Instant now = Instant.now();
        WebSocketSessionManager.CachedMessage message =
                new WebSocketSessionManager.CachedMessage("测试内容", now);

        assertThat(message.getContent()).isEqualTo("测试内容");
        assertThat(message.getTimestamp()).isEqualTo(now);
    }

    @Test
    @DisplayName("测试用户在线状态检查 - 用户不存在")
    void testIsUserOnline_UserNotExists() {
        assertThat(sessionManager.isUserOnline("non-existent")).isFalse();
    }

    @Test
    @DisplayName("测试获取活跃会话数量 - 初始状态")
    void testGetActiveSessionCount_Initial() {
        assertThat(sessionManager.getActiveSessionCount()).isEqualTo(0);
    }

    @Test
    @DisplayName("测试获取在线用户数量 - 初始状态")
    void testGetOnlineUserCount_Initial() {
        assertThat(sessionManager.getOnlineUserCount()).isEqualTo(0);
    }
}
