package com.weiransoft.woagent.core.llm.cachefirst;

import org.junit.jupiter.api.*;
import org.junit.jupiter.api.MethodOrderer.OrderAnnotation;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CacheFirstContextManager 单元测试
 *
 * 测试覆盖 Reasonix Pillar 1 — Cache-First Loop 的三区域上下文管理：
 * - 不可变前缀（Immutable Prefix）：系统提示词 + 工具定义 + few-shots
 * - 仅追加日志（Append-Only Log）：对话历史
 * - 易失草稿（Volatile Scratch）：R1 推理链和临时状态
 *
 * 测试场景：
 * - CFC-001: 前缀管理 — 添加、冻结、完整性验证
 * - CFC-002: 日志管理 — 追加、批量追加、只读视图
 * - CFC-003: 草稿管理 — 写入、读取、清空
 * - CFC-004: 消息构建 — buildMessages 合并前缀和日志
 * - CFC-005: 哈希一致性 — 冻结前后哈希计算和完整性验证
 * - CFC-006: 边界条件 — 空前缀、重复冻结、并发安全
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(OrderAnnotation.class)
@DisplayName("CacheFirstContextManager 单元测试")
class CacheFirstContextManagerTest {

    private CacheFirstContextManager manager;

    @BeforeAll
    void setUp() {
        manager = new CacheFirstContextManager("test-session-001");
    }

    @BeforeEach
    void resetManager() {
        manager = new CacheFirstContextManager("test-session-" + System.nanoTime());
    }

    // ==================== CFC-001: 前缀管理 ====================

    @Test
    @Order(1)
    @DisplayName("CFC-001: 添加前缀消息 — 正常添加")
    void testAddToPrefix_normal() {
        manager.addToPrefix("system", "你是一个智能助手");
        manager.addToPrefix("system", "工具定义: search, analyze");

        assertEquals(2, manager.getPrefixSize(), "前缀消息数量应为 2");
        assertFalse(manager.isPrefixFrozen(), "前缀不应自动冻结");
    }

    @Test
    @Order(2)
    @DisplayName("CFC-001: 冻结后添加前缀消息 — 抛出异常")
    void testAddToPrefix_afterFreeze_throwsException() {
        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();

        IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> manager.addToPrefix("system", "新消息"),
                "冻结后添加前缀消息应抛出 IllegalStateException");

        assertTrue(exception.getMessage().contains("已冻结"), "异常消息应包含'已冻结'");
    }

    @Test
    @Order(3)
    @DisplayName("CFC-001: 重复冻结 — 幂等操作")
    void testFreezePrefix_idempotent() {
        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();
        String hash1 = manager.getPrefixHash();

        manager.freezePrefix();
        String hash2 = manager.getPrefixHash();

        assertEquals(hash1, hash2, "重复冻结不应改变前缀哈希");
        assertTrue(manager.isPrefixFrozen(), "前缀应保持冻结状态");
    }

    // ==================== CFC-002: 日志管理 ====================

    @Test
    @Order(4)
    @DisplayName("CFC-002: 追加日志消息 — 正常追加")
    void testAppendToLog_normal() {
        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();

        manager.appendToLog("user", "你好");
        manager.appendToLog("assistant", "你好！有什么可以帮你的？");

        assertEquals(2, manager.getLogSize(), "日志消息数量应为 2");
    }

    @Test
    @Order(5)
    @DisplayName("CFC-002: 批量追加日志消息")
    void testAppendToLogBatch_normal() {
        List<Map<String, String>> batch = new ArrayList<>();
        batch.add(Map.of("role", "user", "content", "消息1"));
        batch.add(Map.of("role", "assistant", "content", "回复1"));
        batch.add(Map.of("role", "user", "content", "消息2"));

        manager.appendToLogBatch(batch);

        assertEquals(3, manager.getLogSize(), "批量追加后日志数量应为 3");
    }

    @Test
    @Order(6)
    @DisplayName("CFC-002: 日志只读视图 — 修改不影响原始数据")
    void testGetAppendOnlyLog_readOnly() {
        manager.appendToLog("user", "原始消息");

        List<Map<String, String>> logView = manager.getAppendOnlyLog();
        assertEquals(1, logView.size(), "只读视图应包含 1 条消息");

        assertThrows(UnsupportedOperationException.class,
                () -> logView.add(Map.of("role", "user", "content", "新消息")),
                "只读视图应不支持修改");
    }

    // ==================== CFC-003: 草稿管理 ====================

    @Test
    @Order(7)
    @DisplayName("CFC-003: 写入和读取草稿")
    void testScratch_writeAndRead() {
        manager.putScratch("reasoning_chain", "步骤1→步骤2→步骤3");
        manager.putScratch("plan_state", Map.of("currentStep", 2, "totalSteps", 5));

        Object reasoning = manager.getScratch("reasoning_chain");
        assertEquals("步骤1→步骤2→步骤3", reasoning, "草稿值应匹配");

        Object planState = manager.getScratch("plan_state");
        assertNotNull(planState, "草稿 plan_state 不应为空");
    }

    @Test
    @Order(8)
    @DisplayName("CFC-003: 清空草稿")
    void testClearScratch() {
        manager.putScratch("key1", "value1");
        manager.putScratch("key2", "value2");

        manager.clearScratch();

        assertNull(manager.getScratch("key1"), "清空后 key1 应为 null");
        assertNull(manager.getScratch("key2"), "清空后 key2 应为 null");
    }

    @Test
    @Order(9)
    @DisplayName("CFC-003: 读取不存在的草稿键 — 返回 null")
    void testGetScratch_nonExistentKey() {
        assertNull(manager.getScratch("non_existent"), "不存在的键应返回 null");
    }

    // ==================== CFC-004: 消息构建 ====================

    @Test
    @Order(10)
    @DisplayName("CFC-004: buildMessages — 合并前缀和日志")
    void testBuildMessages_combinesPrefixAndLog() {
        manager.addToPrefix("system", "系统提示");
        manager.addToPrefix("system", "工具定义");
        manager.freezePrefix();

        manager.appendToLog("user", "用户消息");
        manager.appendToLog("assistant", "助手回复");

        List<Map<String, String>> messages = manager.buildMessages();

        assertEquals(4, messages.size(), "总消息数应为 4（2前缀 + 2日志）");
        assertEquals("system", messages.get(0).get("role"), "第1条应为 system");
        assertEquals("系统提示", messages.get(0).get("content"), "第1条内容应匹配");
        assertEquals("user", messages.get(2).get("role"), "第3条应为 user");
        assertEquals("assistant", messages.get(3).get("role"), "第4条应为 assistant");
    }

    @Test
    @Order(11)
    @DisplayName("CFC-004: buildMessages — 不包含易失草稿")
    void testBuildMessages_excludesScratch() {
        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();

        manager.appendToLog("user", "用户消息");
        manager.putScratch("reasoning", "R1推理链内容");

        List<Map<String, String>> messages = manager.buildMessages();

        boolean containsScratch = messages.stream()
                .anyMatch(msg -> "reasoning".equals(msg.get("content"))
                        || "R1推理链内容".equals(msg.get("content")));
        assertFalse(containsScratch, "buildMessages 不应包含易失草稿内容");
    }

    @Test
    @Order(12)
    @DisplayName("CFC-004: buildMessages — 返回不可修改列表")
    void testBuildMessages_unmodifiable() {
        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();

        List<Map<String, String>> messages = manager.buildMessages();

        assertThrows(UnsupportedOperationException.class,
                () -> messages.add(Map.of("role", "user", "content", "新消息")),
                "buildMessages 返回的列表应不可修改");
    }

    // ==================== CFC-005: 哈希一致性 ====================

    @Test
    @Order(13)
    @DisplayName("CFC-005: 前缀哈希 — 冻结时计算")
    void testPrefixHash_computedOnFreeze() {
        assertNull(manager.getPrefixHash(), "冻结前哈希应为 null");

        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();

        assertNotNull(manager.getPrefixHash(), "冻结后哈希不应为 null");
        assertTrue(manager.getPrefixHash().length() > 0, "哈希值不应为空字符串");
        assertEquals(64, manager.getPrefixHash().length(), "SHA-256 哈希应为 64 个十六进制字符");
    }

    @Test
    @Order(14)
    @DisplayName("CFC-005: 前缀完整性验证 — 前缀未修改")
    void testVerifyPrefixIntegrity_notModified() {
        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();

        assertTrue(manager.verifyPrefixIntegrity(), "未修改的前缀应通过完整性验证");
    }

    @Test
    @Order(15)
    @DisplayName("CFC-005: 前缀完整性验证 — 未冻结时返回 false")
    void testVerifyPrefixIntegrity_notFrozen() {
        manager.addToPrefix("system", "系统提示");

        assertFalse(manager.verifyPrefixIntegrity(), "未冻结时完整性验证应返回 false");
    }

    @Test
    @Order(16)
    @DisplayName("CFC-005: 相同前缀内容产生相同哈希")
    void testPrefixHash_deterministic() {
        CacheFirstContextManager m1 = new CacheFirstContextManager("session-1");
        CacheFirstContextManager m2 = new CacheFirstContextManager("session-2");

        m1.addToPrefix("system", "你是一个智能助手");
        m1.addToPrefix("system", "工具定义: search");
        m1.freezePrefix();

        m2.addToPrefix("system", "你是一个智能助手");
        m2.addToPrefix("system", "工具定义: search");
        m2.freezePrefix();

        assertEquals(m1.getPrefixHash(), m2.getPrefixHash(),
                "相同内容的前缀应产生相同的 SHA-256 哈希");
    }

    @Test
    @Order(17)
    @DisplayName("CFC-005: 不同前缀内容产生不同哈希")
    void testPrefixHash_differentContent() {
        CacheFirstContextManager m1 = new CacheFirstContextManager("session-1");
        CacheFirstContextManager m2 = new CacheFirstContextManager("session-2");

        m1.addToPrefix("system", "助手A");
        m1.freezePrefix();

        m2.addToPrefix("system", "助手B");
        m2.freezePrefix();

        assertNotEquals(m1.getPrefixHash(), m2.getPrefixHash(),
                "不同内容的前缀应产生不同的哈希");
    }

    // ==================== CFC-006: 边界条件 ====================

    @Test
    @Order(18)
    @DisplayName("CFC-006: 空前缀冻结 — 哈希仍可计算")
    void testFreezePrefix_empty() {
        manager.freezePrefix();

        assertNotNull(manager.getPrefixHash(), "空前缀冻结后哈希不应为 null");
        assertEquals(0, manager.getPrefixSize(), "空前缀大小应为 0");
    }

    @Test
    @Order(19)
    @DisplayName("CFC-006: 空前缀和空日志的 buildMessages")
    void testBuildMessages_empty() {
        manager.freezePrefix();

        List<Map<String, String>> messages = manager.buildMessages();
        assertTrue(messages.isEmpty(), "空前缀和空日志应返回空消息列表");
    }

    @Test
    @Order(20)
    @DisplayName("CFC-006: 多轮对话 — 前缀不变日志递增")
    void testMultiTurn_prefixStableLogGrows() {
        // 初始化前缀
        manager.addToPrefix("system", "你是一个智能助手");
        manager.freezePrefix();
        String originalHash = manager.getPrefixHash();

        // 第1轮
        manager.appendToLog("user", "你好");
        manager.appendToLog("assistant", "你好！");
        assertEquals(2, manager.getLogSize(), "第1轮后日志应为 2");
        assertEquals(originalHash, manager.getPrefixHash(), "第1轮后前缀哈希不变");

        // 第2轮
        manager.appendToLog("user", "帮我搜索");
        manager.appendToLog("assistant", "好的，正在搜索...");
        assertEquals(4, manager.getLogSize(), "第2轮后日志应为 4");
        assertEquals(originalHash, manager.getPrefixHash(), "第2轮后前缀哈希不变");

        // 验证 buildMessages 顺序正确
        List<Map<String, String>> messages = manager.buildMessages();
        assertEquals(5, messages.size(), "总消息数应为 5（1前缀 + 4日志）");
        assertEquals("system", messages.get(0).get("role"), "第1条应为 system 前缀");
        assertEquals("user", messages.get(1).get("role"), "第2条应为 user");
        assertEquals("assistant", messages.get(2).get("role"), "第3条应为 assistant");
    }

    @Test
    @Order(21)
    @DisplayName("CFC-006: 草稿每轮清空 — 模拟 R1 推理链生命周期")
    void testScratch_lifecyclePerTurn() {
        // 第1轮：写入推理链
        manager.putScratch("reasoning", "R1思考过程...");
        manager.putScratch("plan_state", "步骤1");
        assertNotNull(manager.getScratch("reasoning"), "第1轮推理链应存在");

        // 第2轮开始：清空草稿
        manager.clearScratch();
        assertNull(manager.getScratch("reasoning"), "第2轮开始后推理链应被清空");
        assertNull(manager.getScratch("plan_state"), "第2轮开始后 plan_state 应被清空");

        // 第2轮：写入新的推理链
        manager.putScratch("reasoning", "新的R1思考过程...");
        assertEquals("新的R1思考过程...", manager.getScratch("reasoning"), "第2轮推理链应更新");
    }

    @Test
    @Order(22)
    @DisplayName("CFC-006: getSessionId 返回正确的会话ID")
    void testGetSessionId() {
        CacheFirstContextManager m = new CacheFirstContextManager("my-session-123");
        assertEquals("my-session-123", m.getSessionId(), "getSessionId 应返回构造时传入的 ID");
    }

    @Test
    @Order(23)
    @DisplayName("CFC-006: toString 包含关键信息")
    void testToString() {
        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();
        manager.appendToLog("user", "你好");

        String str = manager.toString();
        assertTrue(str.contains("sessionId="), "toString 应包含 sessionId");
        assertTrue(str.contains("prefixSize=1"), "toString 应包含 prefixSize");
        assertTrue(str.contains("logSize=1"), "toString 应包含 logSize");
        assertTrue(str.contains("prefixFrozen=true"), "toString 应包含 prefixFrozen");
    }

    @Test
    @Order(24)
    @DisplayName("CFC-006: 前缀只读视图 — 修改不影响原始数据")
    void testGetImmutablePrefix_readOnly() {
        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();

        List<Map<String, String>> prefixView = manager.getImmutablePrefix();
        assertEquals(1, prefixView.size(), "只读视图应包含 1 条消息");

        assertThrows(UnsupportedOperationException.class,
                () -> prefixView.add(Map.of("role", "system", "content", "新消息")),
                "只读视图应不支持修改");
    }

    @Test
    @Order(25)
    @DisplayName("CFC-006: 工具调用结果追加到日志")
    void testAppendToolResult() {
        manager.addToPrefix("system", "系统提示");
        manager.freezePrefix();

        manager.appendToLog("user", "搜索天气");
        manager.appendToLog("assistant", "[调用工具: search]");
        manager.appendToLog("tool", "上海今天晴，25°C");

        assertEquals(3, manager.getLogSize(), "工具调用后日志应为 3");

        List<Map<String, String>> messages = manager.buildMessages();
        assertEquals("tool", messages.get(3).get("role"), "最后一条应为 tool 角色");
        assertEquals("上海今天晴，25°C", messages.get(3).get("content"), "工具结果内容应匹配");
    }
}
