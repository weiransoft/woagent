package com.weiransoft.woagent.business.boss.notification.channels.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.business.boss.notification.NotificationMessage;
import com.weiransoft.woagent.business.boss.notification.NotificationResult;
import com.weiransoft.woagent.business.boss.notification.NotificationType;
import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * WebSocketNotificationChannel 单元测试
 *
 * 测试范围：
 * - 消息发送
 * - 离线消息缓存
 * - 健康检查
 * - 异常处理
 *
 * @author Test Engineer
 * @since 2026-04-03
 */
@DisplayName("WebSocket 通知渠道测试")
class WebSocketNotificationChannelTest {

    @InjectMocks
    private WebSocketNotificationChannel channel;

    @Mock
    private SimpMessagingTemplate messagingTemplate;

    @Mock
    private WebSocketSessionManager sessionManager;

    @Mock
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // 设置配置属性
        ReflectionTestUtils.setField(channel, "enabled", true);
        ReflectionTestUtils.setField(channel, "priority", 1);
        ReflectionTestUtils.setField(channel, "minPriorityStr", "LOW");
    }

    @Test
    @DisplayName("测试消息发送 - 成功场景")
    void testSend_Success() throws Exception {
        // Given
        NotificationMessage message = NotificationMessage.builder()
                .messageId("msg-001")
                .title("测试通知")
                .content("这是一条测试消息")
                .priority(AgentMessage.MessagePriority.HIGH)
                .type(NotificationType.APPROVAL_REQUEST)
                .timestamp(Instant.now())
                .agentId("agent-001")
                .taskId("task-001")
                .data(new HashMap<>())
                .build();

        when(sessionManager.getActiveSessionCount()).thenReturn(5);
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"messageId\":\"msg-001\"}");

        // When
        Mono<NotificationResult> resultMono = channel.send(message);

        // Then
        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertThat(result.isSuccess()).isTrue();
                    assertThat(result.getMessageId()).isEqualTo("msg-001");
                    assertThat(result.getChannelName()).isEqualTo("websocket");
                    assertThat(result.getDurationMs()).isGreaterThanOrEqualTo(0);
                })
                .verifyComplete();

        verify(messagingTemplate, times(1)).convertAndSend(eq("/topic/boss"), any(Map.class));
    }

    @Test
    @DisplayName("测试消息发送 - 验证消息格式")
    void testSend_MessageFormat() throws Exception {
        // Given
        Map<String, Object> data = new HashMap<>();
        data.put("key1", "value1");

        NotificationMessage message = NotificationMessage.builder()
                .messageId("msg-002")
                .title("批准请求")
                .content("需要您的批准")
                .priority(AgentMessage.MessagePriority.HIGH)
                .type(NotificationType.APPROVAL_REQUEST)
                .timestamp(Instant.now())
                .agentId("agent-002")
                .taskId("task-002")
                .data(data)
                .build();

        when(sessionManager.getActiveSessionCount()).thenReturn(1);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        // When
        channel.send(message).block();

        // Then
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> messageCaptor = ArgumentCaptor.forClass(Map.class);
        verify(messagingTemplate).convertAndSend(eq("/topic/boss"), messageCaptor.capture());

        Map<String, Object> capturedMessage = messageCaptor.getValue();
        assertThat(capturedMessage).containsEntry("messageId", "msg-002");
        assertThat(capturedMessage).containsEntry("type", "APPROVAL_REQUEST");
        assertThat(capturedMessage).containsEntry("title", "批准请求");
        assertThat(capturedMessage).containsEntry("content", "需要您的批准");
        assertThat(capturedMessage).containsEntry("priority", "HIGH");
        assertThat(capturedMessage).containsEntry("agentId", "agent-002");
        assertThat(capturedMessage).containsEntry("taskId", "task-002");
        assertThat(capturedMessage).containsKey("timestamp");
        assertThat(capturedMessage).containsEntry("data", data);
    }

    @Test
    @DisplayName("测试消息发送 - 没有活跃会话时缓存消息")
    void testSend_NoActiveSession_CacheMessage() throws Exception {
        // Given
        NotificationMessage message = NotificationMessage.builder()
                .messageId("msg-003")
                .title("测试通知")
                .content("离线消息")
                .priority(AgentMessage.MessagePriority.NORMAL)
                .type(NotificationType.PROGRESS_FEEDBACK)
                .timestamp(Instant.now())
                .agentId("agent-003")
                .taskId("task-003")
                .data(new HashMap<>())
                .build();

        when(sessionManager.getActiveSessionCount()).thenReturn(0); // 没有活跃会话
        when(objectMapper.writeValueAsString(any())).thenReturn("{\"messageId\":\"msg-003\"}");

        // When
        Mono<NotificationResult> resultMono = channel.send(message);

        // Then
        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertThat(result.isSuccess()).isTrue();
                    assertThat(result.getMessageId()).isEqualTo("msg-003");
                })
                .verifyComplete();

        // 验证消息被缓存
        verify(sessionManager, times(1)).cacheMessage(eq("offline:boss"), anyString());
        // 验证没有发送到主题
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
    }

    @Test
    @DisplayName("测试消息发送 - 异常处理")
    void testSend_Exception() throws Exception {
        // Given
        NotificationMessage message = NotificationMessage.builder()
                .messageId("msg-004")
                .title("测试通知")
                .content("异常测试")
                .priority(AgentMessage.MessagePriority.HIGH)
                .type(NotificationType.EXCEPTION_FEEDBACK)
                .timestamp(Instant.now())
                .agentId("agent-004")
                .taskId("task-004")
                .data(new HashMap<>())
                .build();

        when(sessionManager.getActiveSessionCount()).thenReturn(1);
        when(objectMapper.writeValueAsString(any())).thenThrow(new RuntimeException("JSON 序列化失败"));

        // When
        Mono<NotificationResult> resultMono = channel.send(message);

        // Then
        StepVerifier.create(resultMono)
                .assertNext(result -> {
                    assertThat(result.isSuccess()).isFalse();
                    assertThat(result.getMessageId()).isEqualTo("msg-004");
                    assertThat(result.getChannelName()).isEqualTo("websocket");
                    assertThat(result.getErrorCode()).isEqualTo("WEBSOCKET_SEND_ERROR");
                    assertThat(result.getErrorMessage()).contains("JSON 序列化失败");
                })
                .verifyComplete();
    }

    @Test
    @DisplayName("测试发送缓存消息 - 成功场景")
    void testSendCachedMessages_Success() {
        // Given
        WebSocketSessionManager.CachedMessage cachedMessage1 =
                new WebSocketSessionManager.CachedMessage("{\"content\":\"消息1\"}", Instant.now());
        WebSocketSessionManager.CachedMessage cachedMessage2 =
                new WebSocketSessionManager.CachedMessage("{\"content\":\"消息2\"}", Instant.now());

        when(sessionManager.getCachedMessages("offline:user-001"))
                .thenReturn(List.of(cachedMessage1, cachedMessage2));

        // When
        channel.sendCachedMessages("user-001");

        // Then
        verify(messagingTemplate, times(2)).convertAndSend(eq("/topic/boss"), anyString());
        verify(sessionManager, times(1)).clearCachedMessages("offline:user-001");
    }

    @Test
    @DisplayName("测试发送缓存消息 - 没有缓存消息")
    void testSendCachedMessages_NoCache() {
        // Given
        when(sessionManager.getCachedMessages("offline:user-002"))
                .thenReturn(List.of());

        // When
        channel.sendCachedMessages("user-002");

        // Then
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
        verify(sessionManager, never()).clearCachedMessages(anyString());
    }

    @Test
    @DisplayName("测试发送缓存消息 - 部分消息发送失败")
    void testSendCachedMessages_PartialFailure() {
        // Given
        WebSocketSessionManager.CachedMessage cachedMessage1 =
                new WebSocketSessionManager.CachedMessage("{\"content\":\"消息1\"}", Instant.now());
        WebSocketSessionManager.CachedMessage cachedMessage2 =
                new WebSocketSessionManager.CachedMessage("{\"content\":\"消息2\"}", Instant.now());

        when(sessionManager.getCachedMessages("offline:user-003"))
                .thenReturn(List.of(cachedMessage1, cachedMessage2));

        // 第一条消息发送成功，第二条失败
        doNothing().when(messagingTemplate).convertAndSend(eq("/topic/boss"), eq("{\"content\":\"消息1\"}"));
        doThrow(new RuntimeException("发送失败"))
                .when(messagingTemplate).convertAndSend(eq("/topic/boss"), eq("{\"content\":\"消息2\"}"));

        // When & Then - 不应抛出异常
        assertThatCode(() -> channel.sendCachedMessages("user-003"))
                .doesNotThrowAnyException();

        // 验证仍然清除缓存
        verify(sessionManager, times(1)).clearCachedMessages("offline:user-003");
    }

    @Test
    @DisplayName("测试获取渠道名称")
    void testGetChannelName() {
        // When & Then
        assertThat(channel.getChannelName()).isEqualTo("websocket");
    }

    @Test
    @DisplayName("测试渠道是否启用")
    void testIsEnabled() {
        // When & Then
        assertThat(channel.isEnabled()).isTrue();

        // 修改配置
        ReflectionTestUtils.setField(channel, "enabled", false);
        assertThat(channel.isEnabled()).isFalse();
    }

    @Test
    @DisplayName("测试获取优先级")
    void testGetPriority() {
        // When & Then
        assertThat(channel.getPriority()).isEqualTo(1);

        // 修改配置
        ReflectionTestUtils.setField(channel, "priority", 5);
        assertThat(channel.getPriority()).isEqualTo(5);
    }

    @Test
    @DisplayName("测试获取最小优先级 - 有效配置")
    void testGetMinPriority_Valid() {
        // When & Then
        assertThat(channel.getMinPriority()).isEqualTo(AgentMessage.MessagePriority.LOW);

        // 修改配置
        ReflectionTestUtils.setField(channel, "minPriorityStr", "HIGH");
        assertThat(channel.getMinPriority()).isEqualTo(AgentMessage.MessagePriority.HIGH);
    }

    @Test
    @DisplayName("测试获取最小优先级 - 无效配置使用默认值")
    void testGetMinPriority_Invalid() {
        // Given
        ReflectionTestUtils.setField(channel, "minPriorityStr", "INVALID");

        // When & Then - 应该返回默认值 LOW
        assertThat(channel.getMinPriority()).isEqualTo(AgentMessage.MessagePriority.LOW);
    }

    @Test
    @DisplayName("测试健康检查 - 健康状态")
    void testHealthCheck_Healthy() {
        // Given
        when(sessionManager.getActiveSessionCount()).thenReturn(5);

        // When
        boolean healthy = channel.healthCheck();

        // Then
        assertThat(healthy).isTrue();
    }

    @Test
    @DisplayName("测试健康检查 - 没有活跃会话仍然健康")
    void testHealthCheck_NoActiveSession() {
        // Given
        when(sessionManager.getActiveSessionCount()).thenReturn(0);

        // When
        boolean healthy = channel.healthCheck();

        // Then - 允许没有会话（用户未连接）
        assertThat(healthy).isTrue();
    }

    @Test
    @DisplayName("测试健康检查 - 渠道禁用")
    void testHealthCheck_Disabled() {
        // Given
        ReflectionTestUtils.setField(channel, "enabled", false);
        when(sessionManager.getActiveSessionCount()).thenReturn(5);

        // When
        boolean healthy = channel.healthCheck();

        // Then
        assertThat(healthy).isFalse();
    }

    @Test
    @DisplayName("测试消息发送性能 - 延迟应小于 100ms")
    void testSend_Performance() throws Exception {
        // Given
        NotificationMessage message = NotificationMessage.builder()
                .messageId("msg-perf")
                .title("性能测试")
                .content("测试消息发送延迟")
                .priority(AgentMessage.MessagePriority.NORMAL)
                .type(NotificationType.PROGRESS_FEEDBACK)
                .timestamp(Instant.now())
                .agentId("agent-perf")
                .taskId("task-perf")
                .data(new HashMap<>())
                .build();

        when(sessionManager.getActiveSessionCount()).thenReturn(1);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        // When
        long startTime = System.currentTimeMillis();
        NotificationResult result = channel.send(message).block();
        long endTime = System.currentTimeMillis();

        // Then
        assertThat(result).isNotNull();
        assertThat(result.isSuccess()).isTrue();
        assertThat(endTime - startTime).isLessThan(100); // 延迟应小于 100ms
    }

    @Test
    @DisplayName("测试并发消息发送")
    void testSend_Concurrent() throws Exception {
        // Given
        when(sessionManager.getActiveSessionCount()).thenReturn(1);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        // When - 并发发送 10 条消息
        List<Mono<NotificationResult>> monos = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) {
            NotificationMessage message = NotificationMessage.builder()
                    .messageId("msg-" + i)
                    .title("并发测试")
                    .content("消息 " + i)
                    .priority(AgentMessage.MessagePriority.NORMAL)
                    .type(NotificationType.PROGRESS_FEEDBACK)
                    .timestamp(Instant.now())
                    .agentId("agent-concurrent")
                    .taskId("task-concurrent")
                    .data(new HashMap<>())
                    .build();

            monos.add(channel.send(message));
        }

        // Then
        StepVerifier.create(Mono.when(monos))
                .verifyComplete();

        verify(messagingTemplate, times(10)).convertAndSend(eq("/topic/boss"), any(Map.class));
    }

    @Test
    @DisplayName("测试消息内容为空")
    void testSend_EmptyContent() throws Exception {
        // Given
        NotificationMessage message = NotificationMessage.builder()
                .messageId("msg-empty")
                .title("")
                .content("")
                .priority(AgentMessage.MessagePriority.LOW)
                .type(NotificationType.PROGRESS_FEEDBACK)
                .timestamp(Instant.now())
                .agentId("")
                .taskId("")
                .data(new HashMap<>())
                .build();

        when(sessionManager.getActiveSessionCount()).thenReturn(1);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        // When
        Mono<NotificationResult> resultMono = channel.send(message);

        // Then - 应该正常处理
        StepVerifier.create(resultMono)
                .assertNext(result -> assertThat(result.isSuccess()).isTrue())
                .verifyComplete();
    }

    @Test
    @DisplayName("测试消息数据为 null")
    void testSend_NullData() throws Exception {
        // Given
        NotificationMessage message = NotificationMessage.builder()
                .messageId("msg-null")
                .title("测试")
                .content("测试内容")
                .priority(AgentMessage.MessagePriority.NORMAL)
                .type(NotificationType.PROGRESS_FEEDBACK)
                .timestamp(Instant.now())
                .agentId("agent-null")
                .taskId("task-null")
                .data(null)
                .build();

        when(sessionManager.getActiveSessionCount()).thenReturn(1);
        when(objectMapper.writeValueAsString(any())).thenReturn("{}");

        // When
        Mono<NotificationResult> resultMono = channel.send(message);

        // Then - 应该正常处理
        StepVerifier.create(resultMono)
                .assertNext(result -> assertThat(result.isSuccess()).isTrue())
                .verifyComplete();
    }
}
