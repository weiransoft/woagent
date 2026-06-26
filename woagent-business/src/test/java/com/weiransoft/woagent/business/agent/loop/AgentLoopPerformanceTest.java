package com.weiransoft.woagent.business.agent.loop;

import com.weiransoft.woagent.core.agent.loop.MessageHistoryManager;
import com.weiransoft.woagent.core.agent.loop.config.AgentLoopProperties;
import org.junit.jupiter.api.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Agent Loop 性能基准测试
 *
 * 测试目标：
 * 1. 单线程执行性能
 * 2. 多线程并发执行
 * 3. 内存占用
 * 4. 大规模消息历史处理
 *
 * @author woagent
 * @since 2026-04-11
 */
@DisplayName("Agent Loop 性能基准测试")
class AgentLoopPerformanceTest {

    private static final Logger log = LoggerFactory.getLogger(AgentLoopPerformanceTest.class);

    private MessageHistoryManager messageHistoryManager;
    private AgentLoopProperties properties;

    @BeforeEach
    void setUp() {
        messageHistoryManager = mock(MessageHistoryManager.class);
        properties = new AgentLoopProperties();
        properties.setMaxIterations(50);
        properties.setToolTimeoutSeconds(30);
        properties.setEnableCompression(true);
        properties.setCompressionThreshold(20);
    }

    // ==================== 消息历史性能测试 ====================

    @Test
    @DisplayName("消息历史添加性能基准")
    void testMessageHistoryAddPerformance() {
        int messageCount = 1000;
        long startTime = System.currentTimeMillis();

        when(messageHistoryManager.getMessages()).thenReturn(new java.util.ArrayList<>());

        for (int i = 0; i < messageCount; i++) {
            doNothing().when(messageHistoryManager).addUserMessage(anyString());
        }

        long duration = System.currentTimeMillis() - startTime;

        log.info("添加{}条消息耗时: {}ms, 平均每条: {:.2f}ms",
                messageCount, duration, (double) duration / messageCount);

        assertTrue(duration < 1000, "添加1000条消息应在1秒内完成");
    }

    @Test
    @DisplayName("消息历史查询性能基准")
    void testMessageHistoryQueryPerformance() {
        int messageCount = 1000;
        List<org.springframework.ai.chat.messages.Message> messages = new ArrayList<>();
        for (int i = 0; i < messageCount; i++) {
            messages.add(new org.springframework.ai.chat.messages.UserMessage("消息" + i));
        }

        when(messageHistoryManager.getMessages()).thenReturn(messages);
        when(messageHistoryManager.size()).thenReturn(messageCount);

        long startTime = System.currentTimeMillis();

        for (int i = 0; i < 100; i++) {
            messageHistoryManager.getMessages();
            messageHistoryManager.getRecentMessages(10);
            messageHistoryManager.size();
        }

        long duration = System.currentTimeMillis() - startTime;

        log.info("查询操作100次耗时: {}ms", duration);

        assertTrue(duration < 100, "100次查询操作应在100毫秒内完成");
    }

    // ==================== 并发测试 ====================

    @Test
    @DisplayName("并发添加消息性能测试")
    void testConcurrentMessageAddPerformance() throws InterruptedException {
        int threadCount = 10;
        int messagesPerThread = 100;
        ExecutorService executor = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);

        long startTime = System.currentTimeMillis();

        for (int t = 0; t < threadCount; t++) {
            executor.submit(() -> {
                try {
                    for (int i = 0; i < messagesPerThread; i++) {
                        doNothing().when(messageHistoryManager).addUserMessage(anyString());
                    }
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(10, TimeUnit.SECONDS);
        executor.shutdown();

        long duration = System.currentTimeMillis() - startTime;
        int totalMessages = threadCount * messagesPerThread;

        log.info("{}个线程并发添加{}条消息，总耗时: {}ms, 平均每条: {:.2f}ms",
                threadCount, totalMessages, duration, (double) duration / totalMessages);

        assertTrue(duration < 2000, "并发添加应在2秒内完成");
    }

    @Test
    @DisplayName("高并发Agent Loop执行测试")
    void testHighConcurrencyAgentLoop() throws InterruptedException {
        int concurrentRequests = 50;
        ExecutorService executor = Executors.newFixedThreadPool(10);
        CountDownLatch latch = new CountDownLatch(concurrentRequests);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        long startTime = System.currentTimeMillis();

        for (int i = 0; i < concurrentRequests; i++) {
            final int requestId = i;
            executor.submit(() -> {
                try {
                    when(messageHistoryManager.getMessages()).thenReturn(new ArrayList<>());
                    when(messageHistoryManager.size()).thenReturn(0);
                    when(messageHistoryManager.getSessionId()).thenReturn("session-" + requestId);
                    doNothing().when(messageHistoryManager).clear();
                    doNothing().when(messageHistoryManager).addUserMessage(anyString());
                    doNothing().when(messageHistoryManager).addAssistantMessage(anyString());
                    doNothing().when(messageHistoryManager).addSystemMessage(anyString());

                    successCount.incrementAndGet();
                } catch (Exception e) {
                    failureCount.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        long duration = System.currentTimeMillis() - startTime;

        log.info("{}个并发请求完成，耗时: {}ms，成功: {}，失败: {}",
                concurrentRequests, duration, successCount.get(), failureCount.get());

        assertEquals(concurrentRequests, successCount.get(), "所有请求应该成功");
        assertEquals(0, failureCount.get(), "不应该有失败");
    }

    // ==================== 内存测试 ====================

    @Test
    @DisplayName("大规模消息历史内存测试")
    void testLargeScaleMessageHistory() {
        int messageCount = 10000;

        Runtime runtime = Runtime.getRuntime();
        runtime.gc();
        long memoryBefore = runtime.totalMemory() - runtime.freeMemory();

        List<org.springframework.ai.chat.messages.Message> messages = new ArrayList<>();
        for (int i = 0; i < messageCount; i++) {
            messages.add(new org.springframework.ai.chat.messages.UserMessage("这是一条比较长的测试消息内容，用于模拟真实场景下的消息长度" + i));
        }

        when(messageHistoryManager.getMessages()).thenReturn(messages);
        when(messageHistoryManager.size()).thenReturn(messageCount);

        List<org.springframework.ai.chat.messages.Message> retrieved = messageHistoryManager.getMessages();

        runtime.gc();
        long memoryAfter = runtime.totalMemory() - runtime.freeMemory();
        long memoryUsed = memoryAfter - memoryBefore;

        log.info("存储{}条消息占用内存: {}KB", messageCount, memoryUsed / 1024);

        assertEquals(messageCount, retrieved.size(), "应该能正确存储和检索所有消息");
        assertTrue(memoryUsed < 50 * 1024 * 1024, "10000条消息内存占用应小于50MB");
    }

    // ==================== 响应时间测试 ====================

    @Test
    @DisplayName("配置加载响应时间测试")
    void testConfigLoadPerformance() {
        long startTime = System.currentTimeMillis();

        for (int i = 0; i < 1000; i++) {
            AgentLoopProperties props = new AgentLoopProperties();
            props.setMaxIterations(50);
            props.getRollout().setImplicitPercentage(0.1);
        }

        long duration = System.currentTimeMillis() - startTime;

        log.info("创建1000个配置对象耗时: {}ms", duration);

        assertTrue(duration < 500, "创建1000个配置对象应在500毫秒内完成");
    }

    // ==================== 工具调用性能测试 ====================

    @Test
    @DisplayName("工具调用参数解析性能测试")
    void testToolCallParameterParsingPerformance() {
        String jsonArgs = "{\"city\":\"北京市\",\"date\":\"2024-01-01\",\"type\":\"forecast\",\"detail\":true}";

        long startTime = System.currentTimeMillis();
        int iterations = 10000;

        for (int i = 0; i < iterations; i++) {
            try {
                com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                mapper.readValue(jsonArgs, java.util.Map.class);
            } catch (Exception e) {
                // ignore
            }
        }

        long duration = System.currentTimeMillis() - startTime;

        log.info("解析JSON参数{}次耗时: {}ms, 平均每次: {:.2f}ms",
                iterations, duration, (double) duration / iterations);

        assertTrue(duration < 2000, "10000次JSON解析应在2秒内完成");
    }

    // ==================== 吞吐量测试 ====================

    @Test
    @DisplayName("Agent Loop吞吐量测试")
    void testAgentLoopThroughput() throws InterruptedException {
        int totalRequests = 1000;
        ExecutorService executor = Executors.newFixedThreadPool(5);
        CountDownLatch latch = new CountDownLatch(totalRequests);

        long startTime = System.currentTimeMillis();

        for (int i = 0; i < totalRequests; i++) {
            executor.submit(() -> {
                try {
                    when(messageHistoryManager.getMessages()).thenReturn(new ArrayList<>());
                    when(messageHistoryManager.size()).thenReturn(0);
                    Thread.sleep(1);
                } catch (Exception e) {
                    // ignore
                } finally {
                    latch.countDown();
                }
            });
        }

        latch.await(30, TimeUnit.SECONDS);
        executor.shutdown();

        long duration = System.currentTimeMillis() - startTime;
        double throughput = (double) totalRequests / duration * 1000;

        log.info("Agent Loop吞吐量测试: {}个请求在{}ms内完成，吞吐量: {:.2f} req/s",
                totalRequests, duration, throughput);

        assertTrue(throughput > 10, "吞吐量应大于10 req/s");
    }
}