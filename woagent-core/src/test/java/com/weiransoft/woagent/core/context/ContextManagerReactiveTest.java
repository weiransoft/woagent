package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.ai.chat.messages.Message;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * ContextManager 响应式方法测试
 * 验证 Reactor 化方法的正确性
 *
 * 测试覆盖：
 * - CM-R01: addUserMessageReactive - 响应式添加用户消息
 * - CM-R02: addAssistantMessageReactive - 响应式添加助手消息
 * - CM-R03: getHistoryReactive - 响应式获取历史
 * - CM-R04: getRecentHistoryReactive - 响应式获取最近历史
 * - CM-R05: clearHistoryReactive - 响应式清空历史
 * - CM-R06: compactHistoryReactive - 响应式压缩历史
 * - CM-R07: 并发场景 - 多个会话同时操作
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("ContextManager 响应式方法测试")
public class ContextManagerReactiveTest extends AbstractCoreIntegrationTest {

    @Autowired
    private ContextManager contextManager;

    private static final String SESSION_R1 = "reactive-session-1";
    private static final String SESSION_R2 = "reactive-session-2";

    @BeforeEach
    public void setUp() {
        // 清理测试会话
        contextManager.clearHistory(SESSION_R1);
        contextManager.clearHistory(SESSION_R2);
    }

    @Test
    @Order(1)
    @DisplayName("CM-R01: addUserMessageReactive - 响应式添加用户消息")
    void testAddUserMessageReactive() throws InterruptedException {
        contextManager.addUserMessageReactive(SESSION_R1, "Hello World")
                .block(Duration.ofSeconds(5));

        // 验证同步侧可见
        List<Message> history = contextManager.getHistory(SESSION_R1);
        assertEquals(1, history.size(), "应有1条消息");
    }

    @Test
    @Order(2)
    @DisplayName("CM-R02: addAssistantMessageReactive - 响应式添加助手消息")
    void testAddAssistantMessageReactive() throws InterruptedException {
        contextManager.addAssistantMessageReactive(SESSION_R1, "Hi there")
                .block(Duration.ofSeconds(5));

        List<Message> history = contextManager.getHistory(SESSION_R1);
        assertEquals(1, history.size(), "应有1条消息");
    }

    @Test
    @Order(3)
    @DisplayName("CM-R03: getHistoryReactive - 响应式获取历史")
    void testGetHistoryReactive() {
        // 先通过同步 API 准备数据
        contextManager.addUserMessage(SESSION_R1, "msg1");
        contextManager.addAssistantMessage(SESSION_R1, "msg2");

        List<Message> history = contextManager.getHistoryReactive(SESSION_R1)
                .block(Duration.ofSeconds(5));

        assertNotNull(history, "历史不应为null");
        assertEquals(2, history.size(), "应有2条消息");
    }

    @Test
    @Order(4)
    @DisplayName("CM-R04: getRecentHistoryReactive - 响应式获取最近历史")
    void testGetRecentHistoryReactive() {
        for (int i = 0; i < 20; i++) {
            contextManager.addUserMessage(SESSION_R1, "msg" + i);
        }

        List<Message> recent = contextManager.getRecentHistoryReactive(SESSION_R1, 5)
                .block(Duration.ofSeconds(5));

        assertNotNull(recent, "最近历史不应为null");
        assertEquals(5, recent.size(), "应有5条最近消息");
    }

    @Test
    @Order(5)
    @DisplayName("CM-R05: clearHistoryReactive - 响应式清空历史")
    void testClearHistoryReactive() {
        contextManager.addUserMessage(SESSION_R1, "to be cleared");
        contextManager.clearHistoryReactive(SESSION_R1).block(Duration.ofSeconds(5));

        List<Message> history = contextManager.getHistory(SESSION_R1);
        assertTrue(history.isEmpty(), "清空后历史应为空");
    }

    @Test
    @Order(6)
    @DisplayName("CM-R06: compactHistoryReactive - 响应式压缩历史")
    void testCompactHistoryReactive() {
        for (int i = 0; i < 50; i++) {
            contextManager.addUserMessage(SESSION_R1, "msg" + i);
        }

        contextManager.compactHistoryReactive(SESSION_R1).block(Duration.ofSeconds(5));

        // 压缩后历史应该存在（不会清空，只是合并）
        List<Message> history = contextManager.getHistory(SESSION_R1);
        assertNotNull(history, "压缩后历史不应为null");
    }

    @Test
    @Order(7)
    @DisplayName("CM-R07: 并发场景 - 多会话同时操作")
    void testConcurrentSessions() {
        // 两个会话并发添加
        contextManager.addUserMessageReactive(SESSION_R1, "session1-msg").block(Duration.ofSeconds(5));
        contextManager.addUserMessageReactive(SESSION_R2, "session2-msg").block(Duration.ofSeconds(5));

        List<Message> history1 = contextManager.getHistoryReactive(SESSION_R1)
                .block(Duration.ofSeconds(5));
        List<Message> history2 = contextManager.getHistoryReactive(SESSION_R2)
                .block(Duration.ofSeconds(5));

        assertEquals(1, history1.size(), "SESSION_R1 应有1条消息");
        assertEquals(1, history2.size(), "SESSION_R2 应有1条消息");
        assertEquals("session1-msg", history1.get(0).getContent(), "SESSION_R1 内容应匹配");
        assertEquals("session2-msg", history2.get(0).getContent(), "SESSION_R2 内容应匹配");
    }
}
