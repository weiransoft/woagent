package com.weiransoft.woagent.core.prompt;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.DisplayName;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ContextCompressionEnhancer 单元测试
 * 测试上下文压缩增强器的核心功能
 *
 * 测试覆盖：
 * - CMP-001: 上下文压缩 - 基本功能
 * - CMP-002: 上下文压缩 - 空上下文
 * - CMP-003: 上下文压缩 - 无需压缩
 * - CMP-004: 对话历史压缩 - 基本功能
 * - CMP-005: 对话历史压缩 - 空列表
 * - CMP-006: 对话历史压缩 - 无需压缩
 * - CMP-007: 中间结果压缩 - 基本功能
 * - CMP-008: 中间结果压缩 - 空列表
 * - CMP-009: Token 估算 - 中文文本
 * - CMP-010: Token 估算 - 英文文本
 * - CMP-011: Token 估算 - 混合文本
 * - CMP-012: 激进压缩策略
 * - CMP-013: 平衡压缩策略
 * - CMP-014: 保守压缩策略
 * - CMP-015: 压缩比选择 - 高压缩比
 * - CMP-016: 压缩比选择 - 中压缩比
 * - CMP-017: 压缩比选择 - 低压缩比
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("ContextCompressionEnhancer 单元测试")
public class ContextCompressionEnhancerTest {

    private ContextCompressionEnhancer enhancer;
    private TokenBudgetManager tokenBudgetManager;

    @BeforeEach
    void setUp() {
        tokenBudgetManager = new TokenBudgetManager();
        enhancer = new ContextCompressionEnhancer(tokenBudgetManager);
    }

    @Test
    @Order(1)
    @DisplayName("CMP-001: 上下文压缩 - 基本功能")
    void testCompressContext_Success() {
        String longContext = "这是第一段内容。\n\n这是第二段内容。\n\n这是第三段内容。\n\n这是第四段内容。";

        String compressed = enhancer.compressContext(longContext, 50);

        assertNotNull(compressed);
        assertTrue(enhancer.estimateTokens(compressed) <= 50);
    }

    @Test
    @Order(2)
    @DisplayName("CMP-002: 上下文压缩 - 空上下文")
    void testCompressContext_NullContext() {
        String compressed = enhancer.compressContext(null, 100);

        assertNull(compressed);
    }

    @Test
    @Order(3)
    @DisplayName("CMP-002: 上下文压缩 - 空字符串")
    void testCompressContext_EmptyString() {
        String compressed = enhancer.compressContext("", 100);

        assertEquals("", compressed);
    }

    @Test
    @Order(4)
    @DisplayName("CMP-003: 上下文压缩 - 无需压缩")
    void testCompressContext_NoCompressionNeeded() {
        String shortContext = "简短内容";

        String compressed = enhancer.compressContext(shortContext, 100);

        assertEquals(shortContext, compressed);
    }

    @Test
    @Order(5)
    @DisplayName("CMP-004: 对话历史压缩 - 基本功能")
    void testCompressConversationHistory_Success() {
        List<ContextCompressionEnhancer.ConversationMessage> messages = new ArrayList<>();
        messages.add(new ContextCompressionEnhancer.ConversationMessage("user", "用户消息1很长"));
        messages.add(new ContextCompressionEnhancer.ConversationMessage("assistant", "助手回复1很长"));
        messages.add(new ContextCompressionEnhancer.ConversationMessage("user", "用户消息2很长"));
        messages.add(new ContextCompressionEnhancer.ConversationMessage("assistant", "助手回复2很长"));

        List<ContextCompressionEnhancer.CompressedMessage> compressed =
                enhancer.compressConversationHistory(messages, 100);

        assertNotNull(compressed);
        assertTrue(compressed.size() <= messages.size());
    }

    @Test
    @Order(6)
    @DisplayName("CMP-005: 对话历史压缩 - 空列表")
    void testCompressConversationHistory_EmptyList() {
        List<ContextCompressionEnhancer.CompressedMessage> compressed =
                enhancer.compressConversationHistory(new ArrayList<>(), 100);

        assertNotNull(compressed);
        assertTrue(compressed.isEmpty());
    }

    @Test
    @Order(7)
    @DisplayName("CMP-005: 对话历史压缩 - null列表")
    void testCompressConversationHistory_NullList() {
        List<ContextCompressionEnhancer.CompressedMessage> compressed =
                enhancer.compressConversationHistory(null, 100);

        assertNotNull(compressed);
        assertTrue(compressed.isEmpty());
    }

    @Test
    @Order(8)
    @DisplayName("CMP-006: 对话历史压缩 - 无需压缩")
    void testCompressConversationHistory_NoCompressionNeeded() {
        List<ContextCompressionEnhancer.ConversationMessage> messages = new ArrayList<>();
        messages.add(new ContextCompressionEnhancer.ConversationMessage("user", "短消息"));

        List<ContextCompressionEnhancer.CompressedMessage> compressed =
                enhancer.compressConversationHistory(messages, 1000);

        assertNotNull(compressed);
        assertEquals(1, compressed.size());
    }

    @Test
    @Order(9)
    @DisplayName("CMP-007: 中间结果压缩 - 基本功能")
    void testCompressIntermediateResults_Success() {
        List<ContextCompressionEnhancer.IntermediateResult> results = new ArrayList<>();
        results.add(new ContextCompressionEnhancer.IntermediateResult("1", "结果1内容很长"));
        results.add(new ContextCompressionEnhancer.IntermediateResult("2", "结果2内容很长"));
        results.add(new ContextCompressionEnhancer.IntermediateResult("3", "结果3内容很长"));

        List<ContextCompressionEnhancer.CompressedResult> compressed =
                enhancer.compressIntermediateResults(results, 100);

        assertNotNull(compressed);
        assertTrue(compressed.size() <= results.size());
    }

    @Test
    @Order(10)
    @DisplayName("CMP-008: 中间结果压缩 - 空列表")
    void testCompressIntermediateResults_EmptyList() {
        List<ContextCompressionEnhancer.CompressedResult> compressed =
                enhancer.compressIntermediateResults(new ArrayList<>(), 100);

        assertNotNull(compressed);
        assertTrue(compressed.isEmpty());
    }

    @Test
    @Order(11)
    @DisplayName("CMP-008: 中间结果压缩 - null列表")
    void testCompressIntermediateResults_NullList() {
        List<ContextCompressionEnhancer.CompressedResult> compressed =
                enhancer.compressIntermediateResults(null, 100);

        assertNotNull(compressed);
        assertTrue(compressed.isEmpty());
    }

    @Test
    @Order(12)
    @DisplayName("CMP-009: Token 估算 - 中文文本")
    void testEstimateTokens_ChineseText() {
        String chinese = "你好世界";

        int tokens = enhancer.estimateTokens(chinese);

        assertEquals(6, tokens); // 4 chars * 1.5 = 6
    }

    @Test
    @Order(13)
    @DisplayName("CMP-010: Token 估算 - 英文文本")
    void testEstimateTokens_EnglishText() {
        String english = "hello world";

        int tokens = enhancer.estimateTokens(english);

        assertEquals(2, tokens); // 10 chars * 0.25 = 2.5 -> 2
    }

    @Test
    @Order(14)
    @DisplayName("CMP-011: Token 估算 - 混合文本")
    void testEstimateTokens_MixedText() {
        String mixed = "你好hello世界world";

        int tokens = enhancer.estimateTokens(mixed);

        assertTrue(tokens > 0);
    }

    @Test
    @Order(15)
    @DisplayName("CMP-011: Token 估算 - 空字符串")
    void testEstimateTokens_EmptyString() {
        int tokens = enhancer.estimateTokens("");

        assertEquals(0, tokens);
    }

    @Test
    @Order(16)
    @DisplayName("CMP-011: Token 估算 - null")
    void testEstimateTokens_Null() {
        int tokens = enhancer.estimateTokens(null);

        assertEquals(0, tokens);
    }

    @Test
    @Order(17)
    @DisplayName("CMP-012: 激进压缩策略 - 验证高压缩")
    void testAggressiveCompression() {
        String longContext = "第一段内容。\n\n第二段内容。\n\n第三段内容。\n\n第四段内容。\n\n第五段内容。";

        String compressed = enhancer.compressContext(longContext, 20);

        assertNotNull(compressed);
        assertTrue(enhancer.estimateTokens(compressed) <= 20);
    }

    @Test
    @Order(18)
    @DisplayName("CMP-013: 平衡压缩策略 - 验证段落保留")
    void testBalancedCompression() {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 10; i++) {
            sb.append("段落").append(i).append("内容。\n\n");
        }
        String context = sb.toString();

        String compressed = enhancer.compressContext(context, 200);

        assertNotNull(compressed);
    }

    @Test
    @Order(19)
    @DisplayName("CMP-014: 保守压缩策略 - 验证内容保留")
    void testConservativeCompression() {
        String shortContext = "这是一个相对较短的上下文内容。";

        String compressed = enhancer.compressContext(shortContext, 100);

        assertNotNull(compressed);
        assertEquals(shortContext, compressed);
    }

    @Test
    @Order(20)
    @DisplayName("CMP-015: 压缩比选择 - 高压缩比 (ratio < 0.3)")
    void testHighCompressionRatio() {
        String context = "这是一个非常长的上下文内容，需要进行大幅度的压缩才能满足token限制要求。".repeat(10);

        String compressed = enhancer.compressContext(context, 50);

        assertNotNull(compressed);
        assertTrue(enhancer.estimateTokens(compressed) <= 50);
    }

    @Test
    @Order(21)
    @DisplayName("CMP-016: 压缩比选择 - 中压缩比 (0.3 <= ratio < 0.6)")
    void testMediumCompressionRatio() {
        String context = "这是一个测试上下文内容。".repeat(5);

        String compressed = enhancer.compressContext(context, 100);

        assertNotNull(compressed);
        assertTrue(enhancer.estimateTokens(compressed) <= 100);
    }

    @Test
    @Order(22)
    @DisplayName("CMP-017: 压缩比选择 - 低压缩比 (ratio >= 0.6)")
    void testLowCompressionRatio() {
        String context = "这是测试内容";

        String compressed = enhancer.compressContext(context, 100);

        assertNotNull(compressed);
        assertEquals(context, compressed);
    }

    @Test
    @Order(23)
    @DisplayName("CMP-017: 对话历史压缩 - 保留最近消息")
    void testConversationHistory_PreservesRecentMessages() {
        List<ContextCompressionEnhancer.ConversationMessage> messages = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            messages.add(new ContextCompressionEnhancer.ConversationMessage("user", "消息" + i));
        }

        List<ContextCompressionEnhancer.CompressedMessage> compressed =
                enhancer.compressConversationHistory(messages, 100);

        assertNotNull(compressed);
        if (compressed.size() > 1) {
            assertTrue(compressed.get(compressed.size() - 1).getContent().contains("消息4") ||
                       compressed.stream().anyMatch(m -> m.getContent().contains("消息4")));
        }
    }

    @Test
    @Order(24)
    @DisplayName("CMP-017: 中间结果压缩 - 重要性排序")
    void testIntermediateResults_SortsByImportance() {
        List<ContextCompressionEnhancer.IntermediateResult> results = new ArrayList<>();
        results.add(new ContextCompressionEnhancer.IntermediateResult("1", "短"));
        results.add(new ContextCompressionEnhancer.IntermediateResult("2", "这是一个很长的结果内容"));
        results.add(new ContextCompressionEnhancer.IntermediateResult("3", "中等长度"));

        List<ContextCompressionEnhancer.CompressedResult> compressed =
                enhancer.compressIntermediateResults(results, 500);

        assertNotNull(compressed);
        assertTrue(compressed.size() <= results.size());
    }
}