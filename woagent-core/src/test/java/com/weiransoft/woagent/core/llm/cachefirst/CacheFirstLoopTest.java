package com.weiransoft.woagent.core.llm.cachefirst;

import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMService.LLMResponse;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;
import reactor.core.publisher.Mono;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CacheFirstLoop 集成测试
 *
 * 测试覆盖 Reasonix Pillar 1 — Cache-First Loop 的完整对话循环：
 * - CFL-001: 初始化 — 构建并冻结不可变前缀
 * - CFL-002: 单轮对话 — turn() 方法的完整流程
 * - CFL-003: 多轮对话 — 前缀不变日志递增
 * - CFL-004: 工具调用 — appendToolResult 追加工具结果
 * - CFL-005: 缓存统计 — cacheHitRate 和成本统计
 * - CFL-006: 完整性验证 — verifyIntegrity
 * - CFL-007: 边界条件 — 空参数、空 few-shots
 *
 * 使用 MockLLMService 模拟 DeepSeek API 响应，避免真实 API 调用
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(OrderAnnotation.class)
@DisplayName("CacheFirstLoop 集成测试")
class CacheFirstLoopTest {

    /** 模拟 LLM 服务，返回预设的响应内容 */
    private static class MockLLMService implements LLMService {

        private final String responseContent;
        private final long cacheHitTokens;
        private final long cacheMissTokens;
        private int callCount;
        private List<Map<String, String>> lastFormattedMessages;

        MockLLMService(String responseContent, long cacheHitTokens, long cacheMissTokens) {
            this.responseContent = responseContent;
            this.cacheHitTokens = cacheHitTokens;
            this.cacheMissTokens = cacheMissTokens;
            this.callCount = 0;
        }

        @Override
        public String getName() { return "MockDeepSeek"; }

        @Override
        public LLMServiceType getType() { return LLMServiceType.DEEPSEEK; }

        @Override
        public Mono<Boolean> isAvailable() { return Mono.just(true); }

        @Override
        public Mono<LLMResponse> chat(String userMessage) {
            return Mono.just(LLMResponse.success(responseContent, "deepseek-v4-flash", 100, 50));
        }

        @Override
        public Mono<LLMResponse> chat(String systemPrompt, String userMessage) {
            return Mono.just(LLMResponse.success(responseContent, "deepseek-v4-flash", 100, 50));
        }

        @Override
        public Mono<LLMResponse> chat(List<org.springframework.ai.chat.messages.Message> messages) {
            return chat(messages, Map.of());
        }

        @Override
        public Mono<LLMResponse> chat(List<org.springframework.ai.chat.messages.Message> messages,
                                       Map<String, Object> parameters) {
            return Mono.just(LLMResponse.success(responseContent, "deepseek-v4-flash", 100, 50));
        }

        @Override
        public Mono<LLMResponse> chatWithCacheFirstMessages(
                List<Map<String, String>> formattedMessages, Map<String, Object> parameters) {
            callCount++;
            lastFormattedMessages = formattedMessages;
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("prompt_cache_hit_tokens", cacheHitTokens);
            metadata.put("prompt_cache_miss_tokens", cacheMissTokens);
            metadata.put("provider", "DeepSeek");
            metadata.put("cache_first", true);
            return Mono.just(new LLMResponse(
                    responseContent, "deepseek-v4-flash", 100, 50, 150, 0.001, metadata, true, null));
        }

        @Override
        public reactor.core.publisher.Flux<String> chatStream(String userMessage) {
            return reactor.core.publisher.Flux.just(responseContent);
        }

        @Override
        public reactor.core.publisher.Flux<String> chatStream(String systemPrompt, String userMessage) {
            return reactor.core.publisher.Flux.just(responseContent);
        }

        @Override
        public reactor.core.publisher.Flux<String> chatStream(
                List<org.springframework.ai.chat.messages.Message> messages) {
            return reactor.core.publisher.Flux.just(responseContent);
        }

        @Override
        public void registerFunction(
                org.springframework.ai.model.function.FunctionCallback functionCallback) {}

        @Override
        public void registerFunctions(
                java.util.List<org.springframework.ai.model.function.FunctionCallback> functionCallbacks) {}

        @Override
        public Mono<java.util.List<ModelInfo>> getAvailableModels() {
            return Mono.just(java.util.List.of(
                    new ModelInfo("deepseek-v4-flash", "DeepSeek", 128000, true, true, false, 0.001, 0.004)));
        }

        @Override
        public ModelInfo getCurrentModel() {
            return new ModelInfo("deepseek-v4-flash", "DeepSeek", 128000, true, true, false, 0.001, 0.004);
        }

        @Override
        public void setModel(String modelName) {}

        @Override
        public Mono<Integer> countTokens(String text) { return Mono.just(text.length() / 4); }

        @Override
        public Mono<Integer> countTokens(
                List<org.springframework.ai.chat.messages.Message> messages) { return Mono.just(100); }

        @Override
        public void close() {}
    }

    private CacheFirstLoop loop;
    private MockLLMService mockService;

    @BeforeEach
    void setUp() {
        mockService = new MockLLMService("这是模拟的助手回复", 80, 20);
        CacheFirstContextManager contextManager = new CacheFirstContextManager("test-loop-session");
        loop = new CacheFirstLoop(contextManager, mockService);
    }

    // ==================== CFL-001: 初始化 ====================

    @Test
    @Order(1)
    @DisplayName("CFL-001: 初始化 — 构建并冻结不可变前缀")
    void testInitialize_buildsAndFreezesPrefix() {
        loop.initialize("你是一个智能助手", "工具定义: search, analyze", List.of("示例1", "示例2"));

        assertTrue(loop.getContextManager().isPrefixFrozen(), "初始化后前缀应被冻结");
        assertEquals(4, loop.getContextManager().getPrefixSize(), "前缀应包含 4 条消息（1 system + 1 tools + 2 few-shots）");
        assertNotNull(loop.getContextManager().getPrefixHash(), "前缀哈希不应为空");
    }

    @Test
    @Order(2)
    @DisplayName("CFL-001: 初始化 — 空 few-shots")
    void testInitialize_emptyFewShots() {
        loop.initialize("系统提示", "工具定义", null);

        assertEquals(2, loop.getContextManager().getPrefixSize(), "空前缀应包含 2 条消息（1 system + 1 tools）");
    }

    @Test
    @Order(3)
    @DisplayName("CFL-001: 初始化 — 仅系统提示")
    void testInitialize_systemOnly() {
        loop.initialize("系统提示", null, null);

        assertEquals(1, loop.getContextManager().getPrefixSize(), "仅系统提示时前缀应为 1 条消息");
    }

    // ==================== CFL-002: 单轮对话 ====================

    @Test
    @Order(4)
    @DisplayName("CFL-002: 单轮对话 — turn() 完整流程")
    void testTurn_singleTurn() {
        loop.initialize("系统提示", null, null);

        LLMResponse response = loop.turn("你好").block();

        assertNotNull(response, "响应不应为 null");
        assertTrue(response.success(), "响应应成功");
        assertEquals("这是模拟的助手回复", response.content(), "响应内容应匹配");
        assertEquals(1, loop.getTurnNumber(), "轮次应为 1");
        assertEquals(1, mockService.callCount, "LLM 应被调用 1 次");
    }

    @Test
    @Order(5)
    @DisplayName("CFL-002: turn() — 消息列表包含前缀和用户消息（不含助手回复）")
    void testTurn_messagesIncludePrefixAndLog() {
        loop.initialize("系统提示", "工具定义", null);

        loop.turn("用户消息").block();

        // Mock 接收到的是 LLM 调用时的消息快照：
        // 此时 user 已追加但 assistant 尚未追加（assistant 在 LLM 返回后才追加）
        assertNotNull(mockService.lastFormattedMessages, "消息列表不应为 null");
        assertEquals(3, mockService.lastFormattedMessages.size(),
                "LLM 调用时消息列表应包含 3 条（2前缀 + 1用户，assistant 尚未追加）");
        assertEquals("system", mockService.lastFormattedMessages.get(0).get("role"));
        assertEquals("user", mockService.lastFormattedMessages.get(2).get("role"));
    }

    // ==================== CFL-003: 多轮对话 ====================

    @Test
    @Order(6)
    @DisplayName("CFL-003: 多轮对话 — 前缀不变日志递增")
    void testMultiTurn_prefixStableLogGrows() {
        loop.initialize("系统提示", null, null);
        String prefixHash = loop.getContextManager().getPrefixHash();

        // 第1轮
        loop.turn("你好").block();
        assertEquals(1, loop.getTurnNumber(), "第1轮后 turnNumber 应为 1");
        assertEquals(prefixHash, loop.getContextManager().getPrefixHash(), "第1轮后前缀哈希不变");

        // 第2轮
        loop.turn("帮我搜索").block();
        assertEquals(2, loop.getTurnNumber(), "第2轮后 turnNumber 应为 2");
        assertEquals(prefixHash, loop.getContextManager().getPrefixHash(), "第2轮后前缀哈希不变");

        // 验证消息列表递增
        // 每轮增加2条（user + assistant），加上1条前缀
        // Mock 接收的是第2轮 LLM 调用时的快照：
        // 1前缀 + 2日志(第1轮user+assistant) + 1日志(第2轮user) = 4条
        // （第2轮 assistant 在 LLM 返回后才追加，不在快照中）
        assertEquals(4, mockService.lastFormattedMessages.size(),
                "第2轮 LLM 调用时消息列表应为 4 条（1前缀 + 3日志）");
    }

    @Test
    @Order(7)
    @DisplayName("CFL-003: 多轮对话 — 每轮清空草稿")
    void testMultiTurn_scratchClearedEachTurn() {
        loop.initialize("系统提示", null, null);

        // 手动写入草稿（模拟 R1 推理链）
        loop.getContextManager().putScratch("reasoning", "推理过程...");

        // turn() 应在调用前清空草稿
        loop.turn("你好").block();

        assertNull(loop.getContextManager().getScratch("reasoning"),
                "turn() 后草稿应被清空");
    }

    // ==================== CFL-004: 工具调用 ====================

    @Test
    @Order(8)
    @DisplayName("CFL-004: appendToolResult — 追加工具调用结果")
    void testAppendToolResult() {
        loop.initialize("系统提示", null, null);

        loop.turn("搜索天气").block();
        loop.appendToolResult("[调用 search 工具]", "上海今天晴，25°C");

        assertEquals(4, loop.getContextManager().getLogSize(),
                "工具调用后日志应为 4（1 user + 1 assistant + 1 toolCall + 1 toolResult）");
    }

    // ==================== CFL-005: 缓存统计 ====================

    @Test
    @Order(9)
    @DisplayName("CFL-005: 缓存命中率统计")
    void testCacheStats_hitRate() {
        loop.initialize("系统提示", null, null);

        loop.turn("你好").block();

        assertEquals(80, loop.getTotalCacheHitTokens(), "缓存命中 Token 应为 80");
        assertEquals(20, loop.getTotalCacheMissTokens(), "缓存未命中 Token 应为 20");
        assertEquals(0.8, loop.getCacheHitRate(), 0.01, "缓存命中率应为 80%");
    }

    @Test
    @Order(10)
    @DisplayName("CFL-005: getCacheStats 返回完整统计")
    void testGetCacheStats_complete() {
        loop.initialize("系统提示", null, null);
        loop.turn("你好").block();

        Map<String, Object> stats = loop.getCacheStats();

        assertTrue(stats.containsKey("sessionId"), "统计应包含 sessionId");
        assertTrue(stats.containsKey("turnNumber"), "统计应包含 turnNumber");
        assertTrue(stats.containsKey("cacheHitTokens"), "统计应包含 cacheHitTokens");
        assertTrue(stats.containsKey("cacheMissTokens"), "统计应包含 cacheMissTokens");
        assertTrue(stats.containsKey("cacheHitRate"), "统计应包含 cacheHitRate");
        assertTrue(stats.containsKey("totalCostUsd"), "统计应包含 totalCostUsd");
        assertTrue(stats.containsKey("prefixHash"), "统计应包含 prefixHash");
        assertTrue(stats.containsKey("prefixFrozen"), "统计应包含 prefixFrozen");

        assertEquals(1, stats.get("turnNumber"), "turnNumber 应为 1");
        assertEquals(80L, stats.get("cacheHitTokens"), "cacheHitTokens 应为 80");
    }

    @Test
    @Order(11)
    @DisplayName("CFL-005: 无缓存数据时命中率为 0")
    void testCacheHitRate_noData() {
        MockLLMService noCacheService = new MockLLMService("回复", 0, 0);
        CacheFirstContextManager ctx = new CacheFirstContextManager("no-cache-session");
        CacheFirstLoop noCacheLoop = new CacheFirstLoop(ctx, noCacheService);
        noCacheLoop.initialize("系统提示", null, null);

        assertEquals(0.0, noCacheLoop.getCacheHitRate(), 0.001, "无缓存数据时命中率应为 0");
    }

    // ==================== CFL-006: 完整性验证 ====================

    @Test
    @Order(12)
    @DisplayName("CFL-006: verifyIntegrity — 前缀完整")
    void testVerifyIntegrity_intact() {
        loop.initialize("系统提示", null, null);
        loop.turn("你好").block();

        assertTrue(loop.verifyIntegrity(), "多轮对话后前缀完整性应通过验证");
    }

    // ==================== CFL-007: 边界条件 ====================

    @Test
    @Order(13)
    @DisplayName("CFL-007: 带额外参数的 turn")
    void testTurn_withParameters() {
        loop.initialize("系统提示", null, null);

        Map<String, Object> params = new HashMap<>();
        params.put("model", "deepseek-v4-pro");
        params.put("temperature", 0.7);

        LLMResponse response = loop.turn("你好", params).block();

        assertTrue(response.success(), "带参数的 turn 应成功");
    }

    @Test
    @Order(14)
    @DisplayName("CFL-007: appendMessage 手动追加消息")
    void testAppendMessage_manual() {
        loop.initialize("系统提示", null, null);

        loop.appendMessage("system", "额外的系统消息");
        loop.appendMessage("user", "手动追加的用户消息");

        assertEquals(2, loop.getContextManager().getLogSize(), "手动追加后日志应为 2");
    }

    @Test
    @Order(15)
    @DisplayName("CFL-007: toString 包含关键信息")
    void testToString() {
        loop.initialize("系统提示", null, null);
        loop.turn("你好").block();

        String str = loop.toString();
        assertTrue(str.contains("turn=1"), "toString 应包含轮次");
        assertTrue(str.contains("cacheHitRate"), "toString 应包含缓存命中率");
        assertTrue(str.contains("cost=$"), "toString 应包含成本");
    }

    @Test
    @Order(16)
    @DisplayName("CFL-007: 成本累计统计")
    void testCostAccumulation() {
        loop.initialize("系统提示", null, null);

        loop.turn("你好").block();
        double costAfter1 = loop.getTotalCostUsd();
        assertTrue(costAfter1 > 0, "第1轮后应有成本累计");

        loop.turn("继续").block();
        double costAfter2 = loop.getTotalCostUsd();
        assertTrue(costAfter2 > costAfter1, "第2轮后成本应大于第1轮");
    }
}
