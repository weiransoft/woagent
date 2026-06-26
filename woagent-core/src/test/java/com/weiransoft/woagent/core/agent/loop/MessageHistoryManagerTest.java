package com.weiransoft.woagent.core.agent.loop;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;

import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MessageHistoryManager 单元测试
 *
 * 测试消息历史管理器的核心功能：
 * 1. 消息添加功能
 * 2. 消息查询功能
 * 3. 会话管理功能
 * 4. 历史压缩功能
 * 5. 事件订阅功能
 * 6. 导入导出功能
 *
 * @author woagent
 * @since 2026-04-11
 */
@DisplayName("MessageHistoryManager 单元测试")
class MessageHistoryManagerTest {

    private DefaultMessageHistoryManager messageHistoryManager;

    @BeforeEach
    void setUp() {
        messageHistoryManager = new DefaultMessageHistoryManager();
    }

    // ==================== 消息添加测试 ====================

    @Test
    @DisplayName("添加用户消息")
    void testAddUserMessage() {
        String content = "你好，帮我查一下天气";
        messageHistoryManager.addUserMessage(content);

        List<Message> messages = messageHistoryManager.getMessages();
        assertEquals(1, messages.size());
        assertTrue(messages.get(0) instanceof UserMessage);
        assertEquals(content, messages.get(0).getContent());
    }

    @Test
    @DisplayName("添加助手消息")
    void testAddAssistantMessage() {
        String content = "好的，我来帮你查询天气";
        messageHistoryManager.addAssistantMessage(content);

        List<Message> messages = messageHistoryManager.getMessages();
        assertEquals(1, messages.size());
        assertTrue(messages.get(0) instanceof AssistantMessage);
        assertEquals(content, messages.get(0).getContent());
    }

    @Test
    @DisplayName("添加工具消息")
    void testAddToolMessage() {
        String toolName = "get_weather";
        String result = "北京天气：晴，25度";
        String toolCallId = "call_123";

        messageHistoryManager.addToolMessage(toolName, result, toolCallId);

        List<Message> messages = messageHistoryManager.getMessages();
        assertEquals(1, messages.size());
        assertTrue(messages.get(0) instanceof AssistantMessage);
        assertTrue(messages.get(0).getContent().contains(toolName));
        assertTrue(messages.get(0).getContent().contains(result));
    }

    @Test
    @DisplayName("添加系统消息（应放在最前面）")
    void testAddSystemMessage() {
        String systemContent = "你是一个有用的助手";
        messageHistoryManager.addSystemMessage(systemContent);

        String userContent = "你好";
        messageHistoryManager.addUserMessage(userContent);

        List<Message> messages = messageHistoryManager.getMessages();
        assertEquals(2, messages.size());
        assertTrue(messages.get(0) instanceof SystemMessage);
        assertEquals(systemContent, messages.get(0).getContent());
        assertTrue(messages.get(1) instanceof UserMessage);
    }

    // ==================== 消息查询测试 ====================

    @Test
    @DisplayName("获取完整消息历史")
    void testGetMessages() {
        messageHistoryManager.addUserMessage("用户消息1");
        messageHistoryManager.addAssistantMessage("助手消息1");
        messageHistoryManager.addUserMessage("用户消息2");

        List<Message> messages = messageHistoryManager.getMessages();
        assertEquals(3, messages.size());
    }

    @Test
    @DisplayName("获取最近N条消息")
    void testGetRecentMessages() {
        for (int i = 1; i <= 10; i++) {
            messageHistoryManager.addUserMessage("用户消息" + i);
        }

        List<Message> recentMessages = messageHistoryManager.getRecentMessages(3);
        assertEquals(3, recentMessages.size());
        assertTrue(recentMessages.get(0).getContent().contains("8"));
        assertTrue(recentMessages.get(2).getContent().contains("10"));
    }

    @Test
    @DisplayName("获取最近N条消息当历史不足时返回全部")
    void testGetRecentMessagesWhenHistoryShort() {
        messageHistoryManager.addUserMessage("消息1");
        messageHistoryManager.addUserMessage("消息2");

        List<Message> recentMessages = messageHistoryManager.getRecentMessages(10);
        assertEquals(2, recentMessages.size());
    }

    // ==================== 状态查询测试 ====================

    @Test
    @DisplayName("获取消息数量")
    void testSize() {
        assertEquals(0, messageHistoryManager.size());

        messageHistoryManager.addUserMessage("消息1");
        assertEquals(1, messageHistoryManager.size());

        messageHistoryManager.addUserMessage("消息2");
        assertEquals(2, messageHistoryManager.size());
    }

    @Test
    @DisplayName("检查历史是否为空")
    void testIsEmpty() {
        assertTrue(messageHistoryManager.isEmpty());

        messageHistoryManager.addUserMessage("消息");
        assertFalse(messageHistoryManager.isEmpty());

        messageHistoryManager.clear();
        assertTrue(messageHistoryManager.isEmpty());
    }

    // ==================== 会话管理测试 ====================

    @Test
    @DisplayName("获取和设置会话ID")
    void testSessionId() {
        String sessionId = messageHistoryManager.getSessionId();
        assertNotNull(sessionId);
        assertFalse(sessionId.isEmpty());

        String newSessionId = "new-session-123";
        messageHistoryManager.setSessionId(newSessionId);
        assertEquals(newSessionId, messageHistoryManager.getSessionId());
    }

    // ==================== 历史压缩测试 ====================

    @Test
    @DisplayName("清空历史")
    void testClear() {
        messageHistoryManager.addUserMessage("消息1");
        messageHistoryManager.addAssistantMessage("消息2");

        assertEquals(2, messageHistoryManager.size());

        messageHistoryManager.clear();

        assertEquals(0, messageHistoryManager.size());
        assertTrue(messageHistoryManager.isEmpty());
    }

    @Test
    @DisplayName("压缩历史功能")
    void testCompress() {
        for (int i = 1; i <= 5; i++) {
            messageHistoryManager.addUserMessage("用户消息" + i);
            messageHistoryManager.addAssistantMessage("助手回复" + i);
        }

        assertEquals(10, messageHistoryManager.size());

        String summary = messageHistoryManager.compress("请简要总结对话");

        assertNotNull(summary);
        assertFalse(summary.isEmpty());
        assertTrue(summary.contains("历史摘要"));

        assertTrue(messageHistoryManager.size() < 10);
    }

    @Test
    @DisplayName("空历史压缩")
    void testCompressEmptyHistory() {
        String summary = messageHistoryManager.compress("请简要总结");
        assertEquals("", summary);
    }

    // ==================== 事件订阅测试 ====================

    @Test
    @DisplayName("订阅消息变化事件")
    void testSubscribeToChanges() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(2);
        AtomicReference<Message> receivedMessage = new AtomicReference<>();

        Consumer<Message> consumer = message -> {
            receivedMessage.set(message);
            latch.countDown();
        };

        Consumer<Boolean> unsubscribe = messageHistoryManager.subscribeToChanges(consumer);

        messageHistoryManager.addUserMessage("测试消息1");
        messageHistoryManager.addAssistantMessage("测试消息2");

        boolean completed = latch.await(1, TimeUnit.SECONDS);
        assertTrue(completed);
        assertNotNull(receivedMessage.get());
    }

    @Test
    @DisplayName("取消订阅")
    void testUnsubscribe() throws InterruptedException {
        CountDownLatch latch = new CountDownLatch(1);
        AtomicReference<Message> receivedMessage = new AtomicReference<>();

        Consumer<Message> consumer = message -> {
            receivedMessage.set(message);
            latch.countDown();
        };

        Consumer<Boolean> unsubscribe = messageHistoryManager.subscribeToChanges(consumer);
        unsubscribe.accept(true);

        messageHistoryManager.addUserMessage("测试消息");

        boolean completed = latch.await(500, TimeUnit.MILLISECONDS);
        assertFalse(completed);
        assertNull(receivedMessage.get());
    }

    // ==================== 导入导出测试 ====================

    @Test
    @DisplayName("导出历史")
    void testExport() {
        messageHistoryManager.addUserMessage("消息1");
        messageHistoryManager.addAssistantMessage("消息2");

        List<Message> exported = messageHistoryManager.export();

        assertEquals(2, exported.size());
        assertEquals(2, messageHistoryManager.size());
    }

    @Test
    @DisplayName("从导入恢复历史")
    void testImportHistory() {
        messageHistoryManager.addUserMessage("原有消息");

        Message importMessage1 = new UserMessage("导入消息1");
        Message importMessage2 = new AssistantMessage("导入消息2");
        messageHistoryManager.importHistory(List.of(importMessage1, importMessage2));

        List<Message> messages = messageHistoryManager.getMessages();
        assertEquals(2, messages.size());
        assertEquals("导入消息1", messages.get(0).getContent());
        assertEquals("导入消息2", messages.get(1).getContent());
    }

    @Test
    @DisplayName("导入空历史")
    void testImportEmptyHistory() {
        messageHistoryManager.addUserMessage("原有消息");
        messageHistoryManager.importHistory(List.of());

        // importHistory 在传入空列表时不执行任何操作，保留原有消息
        assertEquals(1, messageHistoryManager.size());
    }

    @Test
    @DisplayName("导入null历史")
    void testImportNullHistory() {
        messageHistoryManager.addUserMessage("原有消息");
        messageHistoryManager.importHistory(null);

        // importHistory 在传入 null 时不执行任何操作，保留原有消息
        assertEquals(1, messageHistoryManager.size());
    }

    // ==================== 工具调用追踪测试 ====================

    @Test
    @DisplayName("记录和获取ToolCall信息")
    void testToolCallInfo() {
        String toolCallId = "call_123";
        String toolName = "get_weather";
        String arguments = "{\"city\":\"北京\"}";

        messageHistoryManager.recordToolCall(toolCallId, toolName, arguments);

        MessageHistoryManager.ToolCallInfo info = messageHistoryManager.getToolCallInfo(toolCallId);

        assertNotNull(info);
        assertEquals(toolCallId, info.toolCallId());
        assertEquals(toolName, info.toolName());
        assertEquals(arguments, info.arguments());
        assertTrue(info.timestamp() > 0);
    }

    @Test
    @DisplayName("获取不存在的ToolCall信息")
    void testGetNonExistentToolCallInfo() {
        MessageHistoryManager.ToolCallInfo info = messageHistoryManager.getToolCallInfo("non_existent");
        assertNull(info);
    }

    // ==================== 线程安全测试 ====================

    @Test
    @DisplayName("多线程添加消息")
    void testConcurrentAddMessages() throws InterruptedException {
        int threadCount = 10;
        int messagesPerThread = 100;
        CountDownLatch latch = new CountDownLatch(threadCount);

        for (int t = 0; t < threadCount; t++) {
            final int threadId = t;
            new Thread(() -> {
                for (int i = 0; i < messagesPerThread; i++) {
                    messageHistoryManager.addUserMessage("Thread-" + threadId + "-Message-" + i);
                }
                latch.countDown();
            }).start();
        }

        boolean completed = latch.await(5, TimeUnit.SECONDS);
        assertTrue(completed);

        assertEquals(threadCount * messagesPerThread, messageHistoryManager.size());
    }
}