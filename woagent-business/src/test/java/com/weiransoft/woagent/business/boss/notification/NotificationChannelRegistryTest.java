package com.weiransoft.woagent.business.boss.notification;

import com.weiransoft.woagent.business.swarm.comm.AgentMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * NotificationChannelRegistry 单元测试
 *
 * 测试范围：
 * - 渠道注册/注销
 * - 渠道查询和过滤
 * - 健康检查机制
 * - 线程安全性
 *
 * @author Test Engineer
 * @since 2026-04-03
 */
@DisplayName("通知渠道注册表测试")
class NotificationChannelRegistryTest {

    private NotificationChannelRegistry registry;

    @Mock
    private NotificationChannel mockChannel1;

    @Mock
    private NotificationChannel mockChannel2;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        registry = new NotificationChannelRegistry();
    }

    @Test
    @DisplayName("测试渠道注册 - 成功场景")
    void testRegisterChannel_Success() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);

        // When
        registry.registerChannel(mockChannel1);

        // Then
        assertThat(registry.getChannelCount()).isEqualTo(1);
        assertThat(registry.hasChannel("websocket")).isTrue();
        assertThat(registry.getChannel("websocket")).isEqualTo(mockChannel1);

        // 验证健康状态已初始化
        NotificationChannelRegistry.ChannelHealth health = registry.getChannelHealth("websocket");
        assertThat(health).isNotNull();
        assertThat(health.isHealthy()).isTrue();
        assertThat(health.getLastCheckTime()).isNotNull();
    }

    @Test
    @DisplayName("测试渠道注册 - 空渠道抛出异常")
    void testRegisterChannel_NullChannel() {
        // When & Then
        assertThatThrownBy(() -> registry.registerChannel(null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Channel cannot be null");
    }

    @Test
    @DisplayName("测试渠道注册 - 空渠道名称抛出异常")
    void testRegisterChannel_EmptyChannelName() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("");

        // When & Then
        assertThatThrownBy(() -> registry.registerChannel(mockChannel1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Channel name cannot be empty");
    }

    @Test
    @DisplayName("测试渠道注册 - 覆盖已存在的渠道")
    void testRegisterChannel_Override() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);

        when(mockChannel2.getChannelName()).thenReturn("websocket");
        when(mockChannel2.getPriority()).thenReturn(2);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.NORMAL);

        // When
        registry.registerChannel(mockChannel1);
        registry.registerChannel(mockChannel2);

        // Then
        assertThat(registry.getChannelCount()).isEqualTo(1);
        assertThat(registry.getChannel("websocket")).isEqualTo(mockChannel2);
    }

    @Test
    @DisplayName("测试渠道注销 - 成功场景")
    void testUnregisterChannel_Success() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        registry.registerChannel(mockChannel1);

        // When
        registry.unregisterChannel("websocket");

        // Then
        assertThat(registry.getChannelCount()).isEqualTo(0);
        assertThat(registry.hasChannel("websocket")).isFalse();
        assertThat(registry.getChannel("websocket")).isNull();
        assertThat(registry.getChannelHealth("websocket")).isNull();
    }

    @Test
    @DisplayName("测试渠道注销 - 不存在的渠道")
    void testUnregisterChannel_NotExists() {
        // When & Then - 不应抛出异常
        assertThatCode(() -> registry.unregisterChannel("non-existent"))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("测试获取所有渠道")
    void testGetAllChannels() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.getPriority()).thenReturn(2);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.NORMAL);

        registry.registerChannel(mockChannel1);
        registry.registerChannel(mockChannel2);

        // When
        List<NotificationChannel> channels = registry.getAllChannels();

        // Then
        assertThat(channels).hasSize(2);
        assertThat(channels).containsExactlyInAnyOrder(mockChannel1, mockChannel2);
    }

    @Test
    @DisplayName("测试获取启用的渠道")
    void testGetEnabledChannels() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.isEnabled()).thenReturn(true);

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.getPriority()).thenReturn(2);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.NORMAL);
        when(mockChannel2.isEnabled()).thenReturn(false);

        registry.registerChannel(mockChannel1);
        registry.registerChannel(mockChannel2);

        // When
        List<NotificationChannel> enabledChannels = registry.getEnabledChannels();

        // Then
        assertThat(enabledChannels).hasSize(1);
        assertThat(enabledChannels).containsExactly(mockChannel1);
    }

    @Test
    @DisplayName("测试根据优先级过滤渠道")
    void testGetChannelsByPriority() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.isEnabled()).thenReturn(true);

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.getPriority()).thenReturn(2);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.HIGH);
        when(mockChannel2.isEnabled()).thenReturn(true);

        registry.registerChannel(mockChannel1);
        registry.registerChannel(mockChannel2);

        // When - 查询 MEDIUM 优先级的消息应该发送到哪些渠道
        List<NotificationChannel> channels = registry.getChannelsByPriority(AgentMessage.MessagePriority.NORMAL);

        // Then - 只有 websocket（最小优先级 LOW）应该接收 MEDIUM 消息
        assertThat(channels).hasSize(1);
        assertThat(channels).containsExactly(mockChannel1);
    }

    @Test
    @DisplayName("测试根据优先级过滤渠道 - 按优先级排序")
    void testGetChannelsByPriority_Sorted() {
        // Given
        NotificationChannel channel3 = mock(NotificationChannel.class);

        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(3);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.isEnabled()).thenReturn(true);

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.getPriority()).thenReturn(1);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel2.isEnabled()).thenReturn(true);

        when(channel3.getChannelName()).thenReturn("dingtalk");
        when(channel3.getPriority()).thenReturn(2);
        when(channel3.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(channel3.isEnabled()).thenReturn(true);

        registry.registerChannel(mockChannel1);
        registry.registerChannel(mockChannel2);
        registry.registerChannel(channel3);

        // When
        List<NotificationChannel> channels = registry.getChannelsByPriority(AgentMessage.MessagePriority.HIGH);

        // Then - 应该按优先级排序（数字越小优先级越高）
        assertThat(channels).hasSize(3);
        assertThat(channels).containsExactly(mockChannel2, channel3, mockChannel1);
    }

    @Test
    @DisplayName("测试获取渠道数量")
    void testGetChannelCount() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.getPriority()).thenReturn(2);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.NORMAL);

        // When & Then
        assertThat(registry.getChannelCount()).isEqualTo(0);

        registry.registerChannel(mockChannel1);
        assertThat(registry.getChannelCount()).isEqualTo(1);

        registry.registerChannel(mockChannel2);
        assertThat(registry.getChannelCount()).isEqualTo(2);
    }

    @Test
    @DisplayName("测试获取启用的渠道数量")
    void testGetEnabledChannelCount() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.isEnabled()).thenReturn(true);

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.getPriority()).thenReturn(2);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.NORMAL);
        when(mockChannel2.isEnabled()).thenReturn(false);

        registry.registerChannel(mockChannel1);
        registry.registerChannel(mockChannel2);

        // When & Then
        assertThat(registry.getEnabledChannelCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("测试健康检查 - 所有渠道健康")
    void testPerformHealthCheck_AllHealthy() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.healthCheck()).thenReturn(true);

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.getPriority()).thenReturn(2);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.NORMAL);
        when(mockChannel2.healthCheck()).thenReturn(true);

        registry.registerChannel(mockChannel1);
        registry.registerChannel(mockChannel2);

        // When
        registry.performHealthCheck();

        // Then
        verify(mockChannel1, times(1)).healthCheck();
        verify(mockChannel2, times(1)).healthCheck();

        assertThat(registry.getChannelHealth("websocket").isHealthy()).isTrue();
        assertThat(registry.getChannelHealth("email").isHealthy()).isTrue();
    }

    @Test
    @DisplayName("测试健康检查 - 部分渠道不健康")
    void testPerformHealthCheck_PartialUnhealthy() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.healthCheck()).thenReturn(true);

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.getPriority()).thenReturn(2);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.NORMAL);
        when(mockChannel2.healthCheck()).thenReturn(false);

        registry.registerChannel(mockChannel1);
        registry.registerChannel(mockChannel2);

        // When
        registry.performHealthCheck();

        // Then
        assertThat(registry.getChannelHealth("websocket").isHealthy()).isTrue();
        assertThat(registry.getChannelHealth("email").isHealthy()).isFalse();
    }

    @Test
    @DisplayName("测试健康检查 - 渠道抛出异常")
    void testPerformHealthCheck_Exception() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.healthCheck()).thenThrow(new RuntimeException("Health check failed"));

        registry.registerChannel(mockChannel1);

        // When
        registry.performHealthCheck();

        // Then - 异常应该被捕获，渠道标记为不健康
        assertThat(registry.getChannelHealth("websocket").isHealthy()).isFalse();
    }

    @Test
    @DisplayName("测试获取所有渠道健康状态")
    void testGetAllChannelHealth() {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.healthCheck()).thenReturn(true);

        when(mockChannel2.getChannelName()).thenReturn("email");
        when(mockChannel2.getPriority()).thenReturn(2);
        when(mockChannel2.getMinPriority()).thenReturn(AgentMessage.MessagePriority.NORMAL);
        when(mockChannel2.healthCheck()).thenReturn(false);

        registry.registerChannel(mockChannel1);
        registry.registerChannel(mockChannel2);
        registry.performHealthCheck();

        // When
        Map<String, NotificationChannelRegistry.ChannelHealth> healthMap = registry.getAllChannelHealth();

        // Then
        assertThat(healthMap).hasSize(2);
        assertThat(healthMap.get("websocket").isHealthy()).isTrue();
        assertThat(healthMap.get("email").isHealthy()).isFalse();
    }

    @Test
    @DisplayName("测试线程安全 - 并发注册渠道")
    void testThreadSafety_ConcurrentRegistration() throws InterruptedException {
        // Given
        int threadCount = 10;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        // When - 并发注册渠道
        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    NotificationChannel channel = mock(NotificationChannel.class);
                    when(channel.getChannelName()).thenReturn("channel-" + index);
                    when(channel.getPriority()).thenReturn(index);
                    when(channel.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);

                    registry.registerChannel(channel);
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        // Then
        assertThat(registry.getChannelCount()).isEqualTo(threadCount);
    }

    @Test
    @DisplayName("测试线程安全 - 并发读写")
    void testThreadSafety_ConcurrentReadWrite() throws InterruptedException {
        // Given
        when(mockChannel1.getChannelName()).thenReturn("websocket");
        when(mockChannel1.getPriority()).thenReturn(1);
        when(mockChannel1.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
        when(mockChannel1.isEnabled()).thenReturn(true);
        registry.registerChannel(mockChannel1);

        int threadCount = 20;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        // When - 并发读写
        for (int i = 0; i < threadCount; i++) {
            final int index = i;
            executor.submit(() -> {
                try {
                    if (index % 2 == 0) {
                        // 读操作
                        registry.getAllChannels();
                        registry.getEnabledChannels();
                        registry.hasChannel("websocket");
                    } else {
                        // 写操作
                        NotificationChannel channel = mock(NotificationChannel.class);
                        when(channel.getChannelName()).thenReturn("temp-" + index);
                        when(channel.getPriority()).thenReturn(index);
                        when(channel.getMinPriority()).thenReturn(AgentMessage.MessagePriority.LOW);
                        registry.registerChannel(channel);
                        registry.unregisterChannel("temp-" + index);
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(5, TimeUnit.SECONDS);
        executor.shutdown();

        // Then - 不应抛出异常，且原始渠道仍然存在
        assertThat(registry.hasChannel("websocket")).isTrue();
    }

    @Test
    @DisplayName("测试 ChannelHealth 模型")
    void testChannelHealthModel() {
        // Given
        Instant now = Instant.now();
        NotificationChannelRegistry.ChannelHealth health =
                new NotificationChannelRegistry.ChannelHealth(true, now);

        // Then
        assertThat(health.isHealthy()).isTrue();
        assertThat(health.getLastCheckTime()).isEqualTo(now);
        assertThat(health.toString()).contains("healthy=true");
        assertThat(health.toString()).contains("lastCheckTime=" + now);
    }
}
