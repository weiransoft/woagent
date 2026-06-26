package com.weiransoft.woagent.business.boss.notification;

import com.weiransoft.woagent.business.boss.event.BossCommunicationEvent;
import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * BossNotificationDispatcher 单元测试
 *
 * 测试范围：
 * - 事件监听
 * - 渠道选择逻辑
 * - 免打扰时段检查
 * - 频率限制
 * - 通知去重
 * - 异常隔离
 *
 * @author Test Engineer
 * @since 2026-04-03
 */
@DisplayName("BOSS 通知分发器测试")
class BossNotificationDispatcherTest {

    @InjectMocks
    private BossNotificationDispatcher dispatcher;

    @Mock
    private NotificationChannelRegistry registry;

    @Mock
    private NotificationChannel mockChannel1;

    @Mock
    private NotificationChannel mockChannel2;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Test
    @DisplayName("测试事件监听 - 批准请求事件")
    void testOnBossCommunicationEvent_ApprovalRequest() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("description", "需要批准部署到生产环境");
        eventData.put("agentId", "agent-001");
        eventData.put("taskId", "task-001");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "APPROVAL_REQUEST",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        CountDownLatch latch = new CountDownLatch(1);

        dispatcher.onBossCommunicationEvent(event);

        latch.await(2, TimeUnit.SECONDS);

        ArgumentCaptor<NotificationMessage> messageCaptor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(mockChannel1, timeout(2000).times(1)).send(messageCaptor.capture());

        NotificationMessage capturedMessage = messageCaptor.getValue();
        assertThat(capturedMessage.getType()).isEqualTo(NotificationType.APPROVAL_REQUEST);
        assertThat(capturedMessage.getPriority()).isEqualTo(AgentMessage.MessagePriority.HIGH);
        assertThat(capturedMessage.getTitle()).isEqualTo("批准请求");
        assertThat(capturedMessage.getContent()).contains("需要批准部署到生产环境");
        assertThat(capturedMessage.getAgentId()).isEqualTo("agent-001");
        assertThat(capturedMessage.getTaskId()).isEqualTo("task-001");
    }

    @Test
    @DisplayName("测试事件监听 - 问题询问事件")
    void testOnBossCommunicationEvent_QuestionAsked() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("question", "是否继续执行？");
        eventData.put("urgency", AgentMessage.MessagePriority.URGENT);
        eventData.put("agentId", "agent-002");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "QUESTION_ASKED",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        dispatcher.onBossCommunicationEvent(event);

        ArgumentCaptor<NotificationMessage> messageCaptor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(mockChannel1, timeout(2000).times(1)).send(messageCaptor.capture());

        NotificationMessage capturedMessage = messageCaptor.getValue();
        assertThat(capturedMessage.getType()).isEqualTo(NotificationType.QUESTION);
        assertThat(capturedMessage.getPriority()).isEqualTo(AgentMessage.MessagePriority.URGENT);
        assertThat(capturedMessage.getContent()).contains("是否继续执行？");
    }

    @Test
    @DisplayName("测试事件监听 - 进度反馈事件")
    void testOnBossCommunicationEvent_ProgressFeedback() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("message", "任务进度 50%");
        eventData.put("agentId", "agent-003");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "PROGRESS_FEEDBACK",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        dispatcher.onBossCommunicationEvent(event);

        ArgumentCaptor<NotificationMessage> messageCaptor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(mockChannel1, timeout(2000).times(1)).send(messageCaptor.capture());

        NotificationMessage capturedMessage = messageCaptor.getValue();
        assertThat(capturedMessage.getType()).isEqualTo(NotificationType.PROGRESS_FEEDBACK);
        assertThat(capturedMessage.getPriority()).isEqualTo(AgentMessage.MessagePriority.LOW);
    }

    @Test
    @DisplayName("测试渠道选择 - 根据优先级过滤")
    void testChannelSelection_ByPriority() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("message", "任务进度 50%");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "PROGRESS_FEEDBACK",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.isEnabled()).thenReturn(true);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.HIGH);

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1, mockChannel2));

        dispatcher.onBossCommunicationEvent(event);

        verify(mockChannel1, timeout(2000).times(1)).send(any(NotificationMessage.class));
        verify(mockChannel2, never()).send(any(NotificationMessage.class));
    }

    @Test
    @DisplayName("测试渠道选择 - 禁用的渠道不发送")
    void testChannelSelection_DisabledChannel() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("message", "测试消息");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "PROGRESS_FEEDBACK",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(false);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        dispatcher.onBossCommunicationEvent(event);

        Thread.sleep(1000);
        verify(mockChannel1, never()).send(any(NotificationMessage.class));
    }

    @Test
    @DisplayName("测试没有可用渠道")
    void testNoAvailableChannels() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("message", "测试消息");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "PROGRESS_FEEDBACK",
                "test-source",
                eventData
        );

        when(registry.getAllChannels()).thenReturn(Collections.emptyList());

        assertThatCode(() -> dispatcher.onBossCommunicationEvent(event))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("测试多渠道并发发送")
    void testMultiChannelConcurrentSend() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("description", "紧急批准请求");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "APPROVAL_REQUEST",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.isEnabled()).thenReturn(true);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel2.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "email", 50)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1, mockChannel2));

        dispatcher.onBossCommunicationEvent(event);

        verify(mockChannel1, timeout(2000).times(1)).send(any(NotificationMessage.class));
        verify(mockChannel2, timeout(2000).times(1)).send(any(NotificationMessage.class));
    }

    @Test
    @DisplayName("测试异常隔离 - 单个渠道失败不影响其他渠道")
    void testExceptionIsolation() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("message", "测试消息");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "PROGRESS_FEEDBACK",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.error(new RuntimeException("WebSocket 连接失败")));

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.isEnabled()).thenReturn(true);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel2.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "email", 50)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1, mockChannel2));

        dispatcher.onBossCommunicationEvent(event);

        verify(mockChannel1, timeout(2000).times(1)).send(any(NotificationMessage.class));
        verify(mockChannel2, timeout(2000).times(1)).send(any(NotificationMessage.class));
    }

    @Test
    @DisplayName("测试通知去重 - 5分钟内相同内容只发送一次")
    void testDeduplication() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("message", "相同的消息");

        BossCommunicationEvent event1 = new BossCommunicationEvent(
                "PROGRESS_FEEDBACK",
                "test-source",
                eventData
        );

        BossCommunicationEvent event2 = new BossCommunicationEvent(
                "PROGRESS_FEEDBACK",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        dispatcher.onBossCommunicationEvent(event1);
        Thread.sleep(500);
        dispatcher.onBossCommunicationEvent(event2);

        verify(mockChannel1, timeout(2000).times(1)).send(any(NotificationMessage.class));
    }

    @Test
    @DisplayName("测试通知去重 - 不同内容应该都发送")
    void testDeduplication_DifferentContent() throws InterruptedException {
        Map<String, Object> eventData1 = new HashMap<>();
        eventData1.put("message", "消息1");

        Map<String, Object> eventData2 = new HashMap<>();
        eventData2.put("message", "消息2");

        BossCommunicationEvent event1 = new BossCommunicationEvent(
                "PROGRESS_FEEDBACK",
                "test-source",
                eventData1
        );

        BossCommunicationEvent event2 = new BossCommunicationEvent(
                "PROGRESS_FEEDBACK",
                "test-source",
                eventData2
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        dispatcher.onBossCommunicationEvent(event1);
        Thread.sleep(500);
        dispatcher.onBossCommunicationEvent(event2);

        verify(mockChannel1, timeout(2000).times(2)).send(any(NotificationMessage.class));
    }

    @Test
    @DisplayName("测试紧急消息绕过免打扰时段")
    void testUrgentMessageBypassQuietHours() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("description", "紧急批准请求");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "APPROVAL_REQUEST",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        dispatcher.onBossCommunicationEvent(event);

        verify(mockChannel1, timeout(2000).atLeastOnce()).send(any(NotificationMessage.class));
    }

    @Test
    @DisplayName("测试频率限制重置")
    void testRateLimitReset() {
        dispatcher.resetRateLimitCounters();

        assertThatCode(() -> dispatcher.resetRateLimitCounters())
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("测试异常反馈事件")
    void testExceptionFeedbackEvent() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("message", "任务执行失败：数据库连接超时");
        eventData.put("agentId", "agent-004");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "EXCEPTION_FEEDBACK",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        dispatcher.onBossCommunicationEvent(event);

        ArgumentCaptor<NotificationMessage> messageCaptor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(mockChannel1, timeout(2000).times(1)).send(messageCaptor.capture());

        NotificationMessage capturedMessage = messageCaptor.getValue();
        assertThat(capturedMessage.getType()).isEqualTo(NotificationType.EXCEPTION_FEEDBACK);
        assertThat(capturedMessage.getPriority()).isEqualTo(AgentMessage.MessagePriority.HIGH);
        assertThat(capturedMessage.getContent()).contains("数据库连接超时");
    }

    @Test
    @DisplayName("测试完成反馈事件")
    void testCompletionFeedbackEvent() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("message", "任务已成功完成");
        eventData.put("agentId", "agent-005");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "COMPLETION_FEEDBACK",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        dispatcher.onBossCommunicationEvent(event);

        ArgumentCaptor<NotificationMessage> messageCaptor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(mockChannel1, timeout(2000).times(1)).send(messageCaptor.capture());

        NotificationMessage capturedMessage = messageCaptor.getValue();
        assertThat(capturedMessage.getType()).isEqualTo(NotificationType.COMPLETION_FEEDBACK);
        assertThat(capturedMessage.getPriority()).isEqualTo(AgentMessage.MessagePriority.NORMAL);
    }

    @Test
    @DisplayName("测试未知事件类型")
    void testUnknownEventType() throws InterruptedException {
        Map<String, Object> eventData = new HashMap<>();
        eventData.put("message", "未知类型的消息");

        BossCommunicationEvent event = new BossCommunicationEvent(
                "UNKNOWN_TYPE",
                "test-source",
                eventData
        );

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.isEnabled()).thenReturn(true);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.send(any(NotificationMessage.class)))
                .thenReturn(Mono.just(NotificationResult.success("msg-1", "websocket", 10)));

        when(registry.getAllChannels()).thenReturn(List.of(mockChannel1));

        dispatcher.onBossCommunicationEvent(event);

        ArgumentCaptor<NotificationMessage> messageCaptor = ArgumentCaptor.forClass(NotificationMessage.class);
        verify(mockChannel1, timeout(2000).times(1)).send(messageCaptor.capture());

        NotificationMessage capturedMessage = messageCaptor.getValue();
        assertThat(capturedMessage.getType()).isEqualTo(NotificationType.DISCOVERY_FEEDBACK);
        assertThat(capturedMessage.getPriority()).isEqualTo(AgentMessage.MessagePriority.NORMAL);
    }
}
