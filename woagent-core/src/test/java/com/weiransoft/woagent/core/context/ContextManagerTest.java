package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.UserMessage;
import reactor.test.StepVerifier;

import java.util.List;

/**
 * ContextManager 单元测试
 * 测试上下文管理器的核心功能
 * 
 * 测试覆盖：
 * - CM-001: 会话管理 - 会话创建和隔离
 * - CM-002: 消息添加 - addUserMessage/addAssistantMessage
 * - CM-003: 历史获取 - getHistory/getRecentHistory
 * - CM-004: 持久化 - 多会话数据隔离
 * - CM-005: 上下文构建 - buildContext
 * - CM-006: 历史压缩 - compactHistory
 * - CM-007: 会话清除 - clearHistory
 * - CM-008: Token估算 - estimateTokens
 * - CM-009: 元数据管理 - SessionMetadata
 * - CM-010: 边界条件 - 空历史/大量消息
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("ContextManager 单元测试")
public class ContextManagerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private ContextManager contextManager;

    private static final String SESSION_1 = "test-session-1";
    private static final String SESSION_2 = "test-session-2";
    private static final String SESSION_3 = "test-session-3";

    @BeforeEach
    public void setUp() {
        /* 清理测试会话 */
        contextManager.clearHistory(SESSION_1);
        contextManager.clearHistory(SESSION_2);
        contextManager.clearHistory(SESSION_3);
    }

    // ==================== CM-001: 会话管理 ====================

    @Test
    @Order(1)
    @DisplayName("CM-001: 新会话初始状态 - 历史为空")
    void testNewSession_EmptyHistory() {
        List<Message> history = contextManager.getHistory(SESSION_1);
        assertNotNull(history, "历史列表不应为空");
        assertTrue(history.isEmpty(), "新会话的历史应为空");
    }

    @Test
    @Order(2)
    @DisplayName("CM-001: 多会话隔离 - 不同会话相互独立")
    void testMultipleSessions_Isolation() {
        /* 在会话1中添加消息 */
        contextManager.addUserMessage(SESSION_1, "会话1的用户消息");

        /* 在会话2中添加消息 */
        contextManager.addUserMessage(SESSION_2, "会话2的用户消息");

        /* 验证会话1 */
        List<Message> history1 = contextManager.getHistory(SESSION_1);
        assertEquals(1, history1.size(), "会话1应有1条消息");

        /* 验证会话2 */
        List<Message> history2 = contextManager.getHistory(SESSION_2);
        assertEquals(1, history2.size(), "会话2应有1条消息");

        /* 验证会话3（未添加任何消息） */
        List<Message> history3 = contextManager.getHistory(SESSION_3);
        assertTrue(history3.isEmpty(), "会话3不应有消息");
    }

    @Test
    @Order(3)
    @DisplayName("CM-001: 会话数量统计")
    void testSessionCount() {
        int initialCount = contextManager.getSessionCount();

        contextManager.addUserMessage(SESSION_1, "消息1");
        contextManager.addUserMessage(SESSION_2, "消息2");

        int finalCount = contextManager.getSessionCount();
        assertTrue(finalCount >= initialCount + 2,
                "会话数量应增加, 初始: " + initialCount + ", 最终: " + finalCount);
    }

    // ==================== CM-002: 消息添加 ====================

    @Test
    @Order(4)
    @DisplayName("CM-002: 添加用户消息 - 成功添加")
    void testAddUserMessage_Success() {
        contextManager.addUserMessage(SESSION_1, "你好，请帮我完成任务");

        List<Message> history = contextManager.getHistory(SESSION_1);
        assertEquals(1, history.size(), "应有1条消息");
        assertTrue(history.get(0) instanceof UserMessage, "第一条消息应为UserMessage");
        assertEquals("你好，请帮我完成任务", history.get(0).getContent(), "消息内容应匹配");
    }

    @Test
    @Order(5)
    @DisplayName("CM-002: 添加助手消息 - 成功添加")
    void testAddAssistantMessage_Success() {
        contextManager.addAssistantMessage(SESSION_1, "好的，我会帮你完成任务");

        List<Message> history = contextManager.getHistory(SESSION_1);
        assertEquals(1, history.size(), "应有1条消息");
        assertTrue(history.get(0) instanceof AssistantMessage, "第一条消息应为AssistantMessage");
        assertEquals("好的，我会帮你完成任务", history.get(0).getContent(), "消息内容应匹配");
    }

    @Test
    @Order(6)
    @DisplayName("CM-002: 交替添加用户和助手消息 - 保持顺序")
    void testAddMixedMessages_OrderPreserved() {
        contextManager.addUserMessage(SESSION_1, "问题1");
        contextManager.addAssistantMessage(SESSION_1, "回答1");
        contextManager.addUserMessage(SESSION_1, "问题2");
        contextManager.addAssistantMessage(SESSION_1, "回答2");

        List<Message> history = contextManager.getHistory(SESSION_1);
        assertEquals(4, history.size(), "应有4条消息");
        assertTrue(history.get(0) instanceof UserMessage, "第1条应为UserMessage");
        assertTrue(history.get(1) instanceof AssistantMessage, "第2条应为AssistantMessage");
        assertTrue(history.get(2) instanceof UserMessage, "第3条应为UserMessage");
        assertTrue(history.get(3) instanceof AssistantMessage, "第4条应为AssistantMessage");
        assertEquals("问题1", history.get(0).getContent(), "第1条内容应匹配");
        assertEquals("回答1", history.get(1).getContent(), "第2条内容应匹配");
    }

    @Test
    @Order(7)
    @DisplayName("CM-002: 添加空字符串消息 - 允许添加")
    void testAddEmptyMessage_Allowed() {
        contextManager.addUserMessage(SESSION_1, "");

        List<Message> history = contextManager.getHistory(SESSION_1);
        assertEquals(1, history.size(), "空消息也应被添加");
    }

    // ==================== CM-003: 历史获取 ====================

    @Test
    @Order(8)
    @DisplayName("CM-003: 获取完整历史 - 返回所有消息")
    void testGetHistory_AllMessages() {
        contextManager.addUserMessage(SESSION_1, "消息A");
        contextManager.addUserMessage(SESSION_1, "消息B");
        contextManager.addUserMessage(SESSION_1, "消息C");

        List<Message> history = contextManager.getHistory(SESSION_1);
        assertEquals(3, history.size(), "应返回所有3条消息");
    }

    @Test
    @Order(9)
    @DisplayName("CM-003: 获取不存在的会话历史 - 返回空列表")
    void testGetHistory_NonExistentSession() {
        List<Message> history = contextManager.getHistory("non-existent-session");
        assertNotNull(history, "历史列表不应为空");
        assertTrue(history.isEmpty(), "不存在的会话应返回空列表");
    }

    @Test
    @Order(10)
    @DisplayName("CM-003: 获取最近N条消息 - N小于总数")
    void testGetRecentHistory_NLessThanTotal() {
        for (int i = 0; i < 10; i++) {
            contextManager.addUserMessage(SESSION_1, "消息" + i);
        }

        List<Message> recent = contextManager.getRecentHistory(SESSION_1, 3);
        assertEquals(3, recent.size(), "应返回3条消息");
        assertEquals("消息7", recent.get(0).getContent(), "第1条应为消息7");
        assertEquals("消息8", recent.get(1).getContent(), "第2条应为消息8");
        assertEquals("消息9", recent.get(2).getContent(), "第3条应为消息9");
    }

    @Test
    @Order(11)
    @DisplayName("CM-003: 获取最近N条消息 - N大于总数")
    void testGetRecentHistory_NGreaterThanTotal() {
        contextManager.addUserMessage(SESSION_1, "消息1");
        contextManager.addUserMessage(SESSION_1, "消息2");

        List<Message> recent = contextManager.getRecentHistory(SESSION_1, 5);
        assertEquals(2, recent.size(), "应返回所有2条消息");
    }

    @Test
    @Order(12)
    @DisplayName("CM-003: 获取最近N条消息 - 空历史")
    void testGetRecentHistory_EmptyHistory() {
        List<Message> recent = contextManager.getRecentHistory(SESSION_1, 5);
        assertTrue(recent.isEmpty(), "空历史应返回空列表");
    }

    // ==================== CM-004: 持久化 ====================

    @Test
    @Order(13)
    @DisplayName("CM-004: 会话数据持久化 - 多次操作后数据完整")
    void testSessionPersistence_DataIntegrity() {
        /* 执行一系列操作 */
        contextManager.addUserMessage(SESSION_1, "初始消息");
        contextManager.addAssistantMessage(SESSION_1, "初始回复");
        contextManager.addUserMessage(SESSION_1, "后续消息");

        /* 验证数据完整性 */
        List<Message> history = contextManager.getHistory(SESSION_1);
        assertEquals(3, history.size(), "应有3条消息");
        assertEquals("初始消息", history.get(0).getContent(), "第1条内容应保留");
        assertEquals("初始回复", history.get(1).getContent(), "第2条内容应保留");
        assertEquals("后续消息", history.get(2).getContent(), "第3条内容应保留");
    }

    @Test
    @Order(14)
    @DisplayName("CM-004: 多会话数据不交叉污染")
    void testMultipleSessions_NoCrossContamination() {
        contextManager.addUserMessage(SESSION_1, "会话1内容");
        contextManager.addUserMessage(SESSION_2, "会话2内容");

        List<Message> history1 = contextManager.getHistory(SESSION_1);
        assertEquals(1, history1.size(), "会话1应有1条消息");
        assertEquals("会话1内容", history1.get(0).getContent(), "会话1内容应匹配");

        List<Message> history2 = contextManager.getHistory(SESSION_2);
        assertEquals(1, history2.size(), "会话2应有1条消息");
        assertEquals("会话2内容", history2.get(0).getContent(), "会话2内容应匹配");
    }

    // ==================== CM-005: 上下文构建 ====================

    @Test
    @Order(15)
    @DisplayName("CM-005: 构建上下文 - Token限制内返回所有消息")
    void testBuildContext_WithinTokenLimit() {
        contextManager.addUserMessage(SESSION_1, "短消息");
        contextManager.addAssistantMessage(SESSION_1, "短回复");

        StepVerifier.create(contextManager.buildContext(SESSION_1, 10000))
                .assertNext(context -> {
                    assertNotNull(context, "构建的上下文不应为空");
                    assertEquals(SESSION_1, context.getSessionId(), "会话ID应匹配");
                    assertEquals(2, context.getMessages().size(), "应包含所有2条消息");
                    assertTrue(context.getTotalTokens() > 0, "Token数应大于0");
                })
                .verifyComplete();
    }

    @Test
    @Order(16)
    @DisplayName("CM-005: 构建上下文 - 空历史返回空上下文")
    void testBuildContext_EmptyHistory() {
        StepVerifier.create(contextManager.buildContext(SESSION_1, 10000))
                .assertNext(context -> {
                    assertNotNull(context, "构建的上下文不应为空");
                    assertEquals(0, context.getMessages().size(), "空历史应有0条消息");
                    assertEquals(0, context.getTotalTokens(), "Token数应为0");
                })
                .verifyComplete();
    }

    @Test
    @Order(17)
    @DisplayName("CM-005: 构建上下文 - Token限制截断")
    void testBuildContext_TokenLimitTruncation() {
        /* 添加大量消息 */
        for (int i = 0; i < 20; i++) {
            contextManager.addUserMessage(SESSION_1, "这是一条比较长的测试消息，用于测试上下文构建的Token限制截断功能" + i);
        }

        StepVerifier.create(contextManager.buildContext(SESSION_1, 50))
                .assertNext(context -> {
                    assertNotNull(context, "构建的上下文不应为空");
                    assertTrue(context.getMessages().size() < 20,
                            "应因Token限制截断: 实际消息数=" + context.getMessages().size());
                    assertTrue(context.getTotalTokens() <= 50,
                            "Token数不应超过限制: 实际=" + context.getTotalTokens());
                })
                .verifyComplete();
    }

    // ==================== CM-006: 历史压缩 ====================

    @Test
    @Order(18)
    @DisplayName("CM-006: 超过最大历史时自动压缩")
    void testCompactHistory_AutoCompact() {
        /* 设置较小的最大历史限制 */
        contextManager.setMaxHistory(5);

        /* 添加超过限制的消息 */
        for (int i = 0; i < 10; i++) {
            contextManager.addUserMessage(SESSION_1, "消息" + i);
        }

        List<Message> history = contextManager.getHistory(SESSION_1);
        assertTrue(history.size() <= 5, "压缩后历史不应超过5条, 实际: " + history.size());
        /* 应保留最近的消息 */
        assertEquals("消息9", history.get(history.size() - 1).getContent(), "最后一条应为最新消息");
    }

    @Test
    @Order(19)
    @DisplayName("CM-006: 手动压缩 - 压缩计数更新")
    void testCompactHistory_ManualCompaction() {
        contextManager.setMaxHistory(10);
        for (int i = 0; i < 20; i++) {
            contextManager.addUserMessage(SESSION_1, "消息" + i);
        }

        ContextManager.SessionMetadata metadata = contextManager.getMetadata(SESSION_1);
        assertNotNull(metadata, "元数据不应为空");
        assertTrue(metadata.getCompactionCount() > 0, "压缩计数应大于0, 实际: " + metadata.getCompactionCount());
    }

    @Test
    @Order(20)
    @DisplayName("CM-006: 未超过限制时不压缩")
    void testCompactHistory_NoCompactionNeeded() {
        contextManager.setMaxHistory(100);

        /* 添加少量消息 */
        for (int i = 0; i < 5; i++) {
            contextManager.addUserMessage(SESSION_1, "消息" + i);
        }

        ContextManager.SessionMetadata metadata = contextManager.getMetadata(SESSION_1);
        assertNotNull(metadata, "元数据不应为空");
        assertEquals(0, metadata.getCompactionCount(), "不应有压缩");
    }

    // ==================== CM-007: 会话清除 ====================

    @Test
    @Order(21)
    @DisplayName("CM-007: 清除会话历史 - 历史和元数据都被清除")
    void testClearHistory_HistoryAndMetadataCleared() {
        contextManager.addUserMessage(SESSION_1, "测试消息");
        contextManager.addAssistantMessage(SESSION_1, "测试回复");

        /* 清除前验证 */
        assertEquals(2, contextManager.getHistory(SESSION_1).size(), "清除前应有2条消息");

        /* 执行清除 */
        contextManager.clearHistory(SESSION_1);

        /* 清除后验证 */
        assertEquals(0, contextManager.getHistory(SESSION_1).size(), "清除后历史应为空");
        assertNull(contextManager.getMetadata(SESSION_1), "清除后元数据应为null");
    }

    @Test
    @Order(22)
    @DisplayName("CM-007: 清除后再添加消息 - 正常工作")
    void testClearHistory_ThenAddMessages() {
        contextManager.addUserMessage(SESSION_1, "旧消息");
        contextManager.clearHistory(SESSION_1);
        contextManager.addUserMessage(SESSION_1, "新消息");

        assertEquals(1, contextManager.getHistory(SESSION_1).size(), "清除后应有1条新消息");
        assertEquals("新消息", contextManager.getHistory(SESSION_1).get(0).getContent(), "新消息内容应匹配");
    }

    // ==================== CM-008: Token估算 ====================

    @Test
    @Order(23)
    @DisplayName("CM-008: Token估算 - 中文文本")
    void testTokenEstimation_ChineseText() {
        /* 中文Token估算，通过构建上下文验证 */
        contextManager.addUserMessage(SESSION_1, "这是一段中文本测试消息用于验证Token估算功能");

        StepVerifier.create(contextManager.buildContext(SESSION_1, 10000))
                .assertNext(context -> {
                    assertTrue(context.getTotalTokens() > 0, "中文文本Token数应大于0");
                })
                .verifyComplete();
    }

    @Test
    @Order(24)
    @DisplayName("CM-008: Token估算 - 英文文本")
    void testTokenEstimation_EnglishText() {
        contextManager.addUserMessage(SESSION_1, "This is a long English text message for testing the token estimation functionality");

        StepVerifier.create(contextManager.buildContext(SESSION_1, 10000))
                .assertNext(context -> {
                    assertTrue(context.getTotalTokens() > 0, "英文文本Token数应大于0");
                })
                .verifyComplete();
    }

    // ==================== CM-009: 元数据管理 ====================

    @Test
    @Order(25)
    @DisplayName("CM-009: 获取会话元数据 - 包含创建时间等")
    void testGetMetadata_ContainsTimestamps() {
        contextManager.addUserMessage(SESSION_1, "消息1");

        ContextManager.SessionMetadata metadata = contextManager.getMetadata(SESSION_1);
        assertNotNull(metadata, "元数据不应为空");
        assertTrue(metadata.getCreatedAt() > 0, "创建时间应大于0");
        assertTrue(metadata.getLastAccessTime() > 0, "最后访问时间应大于0");
        assertEquals(1, metadata.getMessageCount(), "消息计数应为1");
    }

    @Test
    @Order(26)
    @DisplayName("CM-009: 消息计数 - 随消息增加而递增")
    void testMetadata_MessageCountIncrements() {
        assertEquals(0, contextManager.getHistory(SESSION_1).size(), "初始消息数应为0");

        contextManager.addUserMessage(SESSION_1, "消息1");
        assertEquals(1, contextManager.getMetadata(SESSION_1).getMessageCount(), "第1条后计数应为1");

        contextManager.addAssistantMessage(SESSION_1, "回复1");
        assertEquals(2, contextManager.getMetadata(SESSION_1).getMessageCount(), "第2条后计数应为2");

        contextManager.addUserMessage(SESSION_1, "消息2");
        assertEquals(3, contextManager.getMetadata(SESSION_1).getMessageCount(), "第3条后计数应为3");
    }

    // ==================== CM-010: 边界条件 ====================

    @Test
    @Order(27)
    @DisplayName("CM-010: 回退默认最大历史配置")
    void testRestoreDefaultMaxHistory() {
        /* 先设置较大值 */
        contextManager.setMaxHistory(100);

        /* 恢复默认值 */
        contextManager.setMaxHistory(50);

        /* 验证设置生效 */
        for (int i = 0; i < 60; i++) {
            contextManager.addUserMessage(SESSION_1, "消息" + i);
        }

        List<Message> history = contextManager.getHistory(SESSION_1);
        assertTrue(history.size() <= 50, "恢复默认后历史不应超过50条, 实际: " + history.size());
    }

    @Test
    @Order(28)
    @DisplayName("CM-010: 大量消息添加 - 性能和正确性")
    void testLargeNumberOfMessages_Performance() {
        contextManager.setMaxHistory(200);

        /* 添加200条消息 */
        for (int i = 0; i < 200; i++) {
            contextManager.addUserMessage(SESSION_1, "消息" + i);
        }

        List<Message> history = contextManager.getHistory(SESSION_1);
        assertEquals(200, history.size(), "应有200条消息");

        /* 获取最近的10条 */
        List<Message> recent = contextManager.getRecentHistory(SESSION_1, 10);
        assertEquals(10, recent.size(), "应有10条最近消息");
        assertEquals("消息199", recent.get(9).getContent(), "最后一条应为消息199");
    }

    // ==================== 辅助断言方法 ====================

    private void assertNotNull(Object object, String message) {
        if (object == null) {
            throw new AssertionError(message);
        }
    }

    private void assertNull(Object object, String message) {
        if (object != null) {
            throw new AssertionError(message);
        }
    }

    private void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private void assertEquals(Object expected, Object actual, String message) {
        if (expected == null && actual == null) {
            return;
        }
        if (expected != null && expected.equals(actual)) {
            return;
        }
        throw new AssertionError(message + " - 期望: " + expected + ", 实际: " + actual);
    }
}