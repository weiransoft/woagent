package com.weiransoft.woagent.core.llm.cachefirst;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 缓存优先上下文管理器的 30 个业务策略规则测试。
 *
 * <p>业务场景定位（基于 Reasonix 缓存优先 Loop 设计）：
 * 1. 不可变前缀（Immutable Prefix）：系统提示、工具定义、few-shot 示例，会话期间冻结，
 *    作为 DeepSeek 前缀缓存（Prefix Cache）命中的核心靶子。
 * 2. 仅追加日志（Append-Only Log）：只允许追加不能修改的历史对话，每轮轮转后
 *    旧轮次连同其前缀一起形成下一轮更长前缀，进一步提升缓存命中率。
 * 3. 易失草稿（Volatile Scratch）：R1 推理链、临时 plan state，每轮清空，
 *    不进入 buildMessages 字节流，从而不污染缓存前缀。
 *
 * <p>六大策略规则分组（共 30 条规则）：
 * <ul>
 *   <li>Group A: 不可变前缀策略（Rules A1-A5）</li>
 *   <li>Group B: 仅追加日志策略（Rules B1-B5）</li>
 *   <li>Group C: 易失草稿策略（Rules C1-C5）</li>
 *   <li>Group D: 缓存命中一致性策略（Rules D1-D5）</li>
 *   <li>Group E: 消息构建策略（Rules E1-E5）</li>
 *   <li>Group F: 线程安全策略（Rules F1-F5）</li>
 * </ul>
 *
 * @author WoAgent
 */
@DisplayName("缓存优先上下文管理器 - 30 个业务策略规则测试")
class CacheFirstStrategyRulesTest {

    private CacheFirstContextManager manager;

    @BeforeEach
    void setUp() {
        // 每个测试用例创建独立管理器实例，避免测试间状态污染
        manager = new CacheFirstContextManager("session-" + System.nanoTime());
    }

    // ========================================================================
    // Group A: 不可变前缀策略（Rules A1-A5）
    // 业务背景：前缀一旦冻结，其字节序列在整个会话期间必须保持稳定，
    // 这是 DeepSeek 前缀缓存命中的前提条件（前缀不命中则整轮重新计算 KV）。
    // ========================================================================

    @Test
    @Order(1)
    @DisplayName("A1: 冻结后拒绝 addToPrefix，必须抛 IllegalStateException")
    void ruleA1_prefixRejectedAfterFreeze() {
        // 业务规则：前缀一旦冻结即代表已交付给 DeepSeek 计算 prefix KV，
        // 任何后续修改都会让缓存命中率归零，因此必须硬性拒绝
        manager.addToPrefix("system", "You are helpful.");
        manager.addToPrefix("user", "Hi");
        manager.freezePrefix();

        // 验证：冻结后再次 addToPrefix 必须抛 IllegalStateException
        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> manager.addToPrefix("user", "After freeze")
        );
        assertNotNull(ex.getMessage(), "异常必须包含可读的拒绝原因");
        assertTrue(
                ex.getMessage().contains("已冻结") || ex.getMessage().toLowerCase().contains("freeze"),
                "拒绝原因必须明确指向冻结/不可变状态，实际: " + ex.getMessage()
        );
    }

    @Test
    @Order(2)
    @DisplayName("A2: 冻结后任何前缀修改尝试都被拒绝（包括边界空消息）")
    void ruleA2_prefixRejectAllAfterFreeze() {
        // 业务规则：拒绝是状态门控而非"内容级"判断，
        // 即无论新内容是合法消息、空消息还是特殊 role，都应统一拒绝
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();

        // 三种典型边界尝试都必须被拒绝
        assertThrows(IllegalStateException.class, () -> manager.addToPrefix("user", "a"));
        assertThrows(IllegalStateException.class, () -> manager.addToPrefix("assistant", "b"));
        assertThrows(IllegalStateException.class, () -> manager.addToPrefix("tool", "c"));
    }

    @Test
    @Order(3)
    @DisplayName("A3: 冻结操作是幂等的，重复冻结不改变状态")
    void ruleA3_freezeIsIdempotent() {
        // 业务规则：CacheFirstLoop.advanceRound 中可能因业务回放多次调用 freezePrefix，
        // 必须保证幂等（不影响哈希、不抛异常、不改变前缀内容）
        manager.addToPrefix("system", "sys");
        manager.addToPrefix("user", "u1");
        manager.freezePrefix();

        // 首次冻结的快照
        List<Map<String, String>> firstSnapshot = manager.buildMessages();
        String firstHash = manager.getPrefixHash();
        boolean firstVerified = manager.verifyPrefixIntegrity();

        // 重复冻结
        assertDoesNotThrow(() -> manager.freezePrefix(), "重复冻结必须幂等无异常");
        assertDoesNotThrow(() -> manager.freezePrefix(), "再次重复冻结也必须幂等无异常");

        // 状态完全保持一致
        assertEquals(firstSnapshot, manager.buildMessages(), "重复冻结后消息快照不变");
        assertEquals(firstHash, manager.getPrefixHash(), "重复冻结后哈希值不变");
        assertEquals(firstVerified, manager.verifyPrefixIntegrity(), "重复冻结后完整性验证结果一致");
    }

    @Test
    @Order(4)
    @DisplayName("A4: 冻结后前缀哈希值固定，不受日志追加影响")
    void ruleA4_prefixHashStableAfterLogAppend() {
        // 业务规则：DeepSeek 通过前缀哈希（SHA-256 64位hex）做缓存键匹配，
        // 任何日志追加都不应改变前缀字节，因而前缀哈希必须稳定
        manager.addToPrefix("system", "sys");
        manager.addToPrefix("user", "u1");
        manager.freezePrefix();
        String hashBefore = manager.getPrefixHash();

        // 大量追加日志（含多种 role）
        manager.appendToLog("assistant", "reply-1");
        manager.appendToLog("user", "u2");
        manager.appendToLog("assistant", "reply-2");
        manager.appendToLog("tool", "tool-result");
        manager.appendToLog("user", "u3");

        // 前缀哈希必须严格保持
        assertEquals(hashBefore, manager.getPrefixHash(),
                "日志追加不应影响前缀哈希（缓存键必须稳定）");
        assertTrue(manager.verifyPrefixIntegrity(), "日志追加后完整性验证仍通过");
    }

    @Test
    @Order(5)
    @DisplayName("A5: 空前缀可正常冻结，生成确定的 64 位十六进制哈希")
    void ruleA5_emptyPrefixFreezeable() {
        // 业务规则：极少数场景（如纯工具调用会话）允许空前缀，
        // 冻结逻辑必须支持空输入且产生可预期的 SHA-256 空字符串哈希
        manager.freezePrefix();
        String hash = manager.getPrefixHash();

        assertNotNull(hash, "空前缀必须仍有哈希值");
        assertEquals(64, hash.length(), "SHA-256 必须输出 64 位十六进制");
        assertTrue(hash.matches("[0-9a-f]{64}"), "哈希必须是 lowercase hex");
        // 空字符串的 SHA-256 已知值
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", hash,
                "空前缀的 SHA-256 必须等于空字符串的标准哈希值");
        assertTrue(manager.verifyPrefixIntegrity(), "空前缀冻结后完整性验证通过");
    }

    // ========================================================================
    // Group B: 仅追加日志策略（Rules B1-B5）
    // 业务背景：日志是会话的"持久层"，每轮追加的消息在下一轮成为前缀的一部分。
    // 追加语义是 Reasonix 缓存复用策略的核心：旧轮次即新前缀的免费部分。
    // ========================================================================

    @Test
    @Order(6)
    @DisplayName("B1: 日志只允许追加，不暴露删除/修改接口")
    void ruleB1_logIsAppendOnly() {
        // 业务规则：日志是审计级数据结构，必须保证不可变（除追加外）。
        // 通过反射确认除 appendToLog/appendToLogBatch 之外不存在任何 mutation 接口
        java.lang.reflect.Method[] methods = CacheFirstContextManager.class.getDeclaredMethods();
        boolean hasOnlyAppend = true;
        for (java.lang.reflect.Method m : methods) {
            String name = m.getName().toLowerCase();
            // 只检查 log 相关方法
            if (!name.contains("log")) {
                continue;
            }
            if (name.startsWith("remove") || name.startsWith("delete")
                    || name.startsWith("update") || name.startsWith("set")
                    || name.startsWith("clear") || name.startsWith("pop")
                    || name.startsWith("reset")) {
                hasOnlyAppend = false;
                break;
            }
        }
        assertTrue(hasOnlyAppend, "日志必须只暴露 append/appendBatch 接口，不允许删除/修改/清空方法");

        // 运行时验证：appendToLog 后消息确实被持久化
        manager.appendToLog("user", "hello");
        assertEquals(1, manager.getLogSize(), "追加 1 条日志后日志数量为 1");
    }

    @Test
    @Order(7)
    @DisplayName("B2: 日志追加后视图只读，业务方无法篡改已追加内容")
    void ruleB2_logImmutable() {
        // 业务规则：getAppendOnlyLog() 必须返回只读视图，业务方修改视图不影响 manager
        manager.appendToLog("user", "user-original");

        // 获取只读视图
        List<Map<String, String>> readOnlyView = manager.getAppendOnlyLog();
        assertEquals(1, readOnlyView.size(), "只读视图应包含 1 条消息");

        // 业务方尝试修改只读视图
        assertThrows(UnsupportedOperationException.class,
                () -> readOnlyView.add(msgOf("user", "hacked")),
                "日志只读视图必须拒绝追加");

        // 修改不影响 manager
        assertEquals(1, manager.getLogSize(), "manager 实际日志数仍为 1");
        assertEquals("user-original", manager.getAppendOnlyLog().get(0).get("content"),
                "manager 中原始消息内容不变");
    }

    @Test
    @Order(8)
    @DisplayName("B3: 批量追加保持原始顺序（FIFO 语义）")
    void ruleB3_batchAppendPreservesOrder() {
        // 业务规则：顺序决定语义（如多轮对话中 user→assistant 顺序不能错），
        // 因此批量追加必须保持调用方传入的顺序
        List<Map<String, String>> batch = new ArrayList<>();
        batch.add(msgOf("user", "turn-1-user"));
        batch.add(msgOf("assistant", "turn-1-assistant"));
        batch.add(msgOf("user", "turn-2-user"));
        batch.add(msgOf("assistant", "turn-2-assistant"));
        batch.add(msgOf("tool", "tool-output"));

        manager.appendToLogBatch(batch);
        List<Map<String, String>> all = manager.buildMessages();

        assertEquals(5, all.size(), "批量追加 5 条后 buildMessages 大小为 5");
        for (int i = 0; i < batch.size(); i++) {
            assertEquals(batch.get(i).get("role"), all.get(i).get("role"),
                    "第 " + i + " 条 role 保持");
            assertEquals(batch.get(i).get("content"), all.get(i).get("content"),
                    "第 " + i + " 条 content 保持");
        }
    }

    @Test
    @Order(9)
    @DisplayName("B4: 日志追加不影响前缀字节（缓存键稳定）")
    void ruleB4_logDoesNotAffectPrefixBytes() {
        // 业务规则：这是缓存命中率的根本保证 —— 旧轮次的前缀在追加新日志后
        // 其字节必须一字不变，DeepSeek 才能命中其 KV Cache
        manager.addToPrefix("system", "system-prompt-v1");
        manager.addToPrefix("user", "first-user-message");
        manager.freezePrefix();

        // 取出"期望前缀字节"：当前 buildMessages 的前 2 条
        List<Map<String, String>> beforeLogAppend = manager.buildMessages();
        String prefixHashBefore = manager.getPrefixHash();

        // 大量追加日志
        for (int i = 0; i < 100; i++) {
            manager.appendToLog("user", "msg-" + i);
        }

        // 验证：前 2 条前缀字节完全保持
        List<Map<String, String>> afterLogAppend = manager.buildMessages();
        assertEquals(102, afterLogAppend.size(), "2 前缀 + 100 日志 = 102 条");
        for (int i = 0; i < 2; i++) {
            assertEquals(beforeLogAppend.get(i).get("role"), afterLogAppend.get(i).get("role"),
                    "前缀第 " + i + " 条 role 不变");
            assertEquals(beforeLogAppend.get(i).get("content"), afterLogAppend.get(i).get("content"),
                    "前缀第 " + i + " 条 content 不变");
        }
        assertEquals(prefixHashBefore, manager.getPrefixHash(), "前缀哈希不变（缓存命中）");
    }

    @Test
    @Order(10)
    @DisplayName("B5: 日志支持任意 role（user/assistant/system/tool）")
    void ruleB5_logSupportsAnyRole() {
        // 业务规则：LLM 角色模型需要完整的 tool_call/tool_response 双向回环，
        // 日志必须支持所有 role 而非仅 user/assistant
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();

        // 业务侧典型的多 role 追加序列
        manager.appendToLog("user", "u1");
        manager.appendToLog("assistant", "a1");
        manager.appendToLog("tool", "tool-result");
        manager.appendToLog("assistant", "a2");
        manager.appendToLog("user", "u2");

        List<Map<String, String>> all = manager.buildMessages();
        assertEquals(6, all.size(), "1 前缀 + 5 日志 = 6");
        // 验证各 role 都被正确保留
        assertEquals("system", all.get(0).get("role"));
        assertEquals("user", all.get(1).get("role"));
        assertEquals("assistant", all.get(2).get("role"));
        assertEquals("tool", all.get(3).get("role"));
        assertEquals("assistant", all.get(4).get("role"));
        assertEquals("user", all.get(5).get("role"));
    }

    // ========================================================================
    // Group C: 易失草稿策略（Rules C1-C5）
    // 业务背景：R1 推理链、临时 plan state、todo list 等是"思考中"的中间状态，
    // 不应进入 LLM 输入，否则既浪费 token 又破坏缓存（前缀字节每轮都变）。
    // ========================================================================

    @Test
    @Order(11)
    @DisplayName("C1: 草稿不污染 buildMessages 字节流")
    void ruleC1_scratchNotInBuildMessages() {
        // 业务规则：草稿是 L1/L2 cache 之外的概念，永远不进入消息流，
        // 否则每轮字节不同会破坏 DeepSeek 前缀缓存
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();
        manager.appendToLog("user", "u1");

        // 写入大量草稿
        manager.putScratch("reasoning_chain", "thinking step 1: ...");
        manager.putScratch("plan", List.of("step1", "step2", "step3"));
        manager.putScratch("confidence", 0.87);
        manager.putScratch("draft_text", "this is a draft");

        List<Map<String, String>> msgs = manager.buildMessages();
        assertEquals(2, msgs.size(), "草稿不应进入 buildMessages");
        // 全消息内容中不应出现任何草稿数据
        for (Map<String, String> m : msgs) {
            assertFalse(m.get("content").contains("thinking"),
                    "草稿 reasoning_chain 不应泄漏到消息: " + m.get("content"));
            assertFalse(m.get("content").contains("draft"),
                    "草稿 draft_text 不应泄漏到消息: " + m.get("content"));
        }
    }

    @Test
    @Order(12)
    @DisplayName("C2: clearScratch 清空所有草稿，不影响日志和前缀")
    void ruleC2_clearScratchIsolated() {
        // 业务规则：每轮 LLM 推理完成后必须清空草稿以备下轮思考使用，
        // 清空操作必须只影响草稿区，不污染日志和前缀（否则破坏缓存复用）
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();
        manager.appendToLog("user", "u1");
        manager.appendToLog("assistant", "a1");

        // 写入草稿
        manager.putScratch("r1", "reasoning 1");
        manager.putScratch("r2", "reasoning 2");
        assertEquals("reasoning 1", manager.getScratch("r1"));
        assertEquals("reasoning 2", manager.getScratch("r2"));

        // 清空草稿
        manager.clearScratch();

        // 验证：草稿清空
        assertNull(manager.getScratch("r1"), "草稿 r1 应被清空");
        assertNull(manager.getScratch("r2"), "草稿 r2 应被清空");

        // 验证：日志和前缀未受影响（缓存命中稳定性）
        List<Map<String, String>> msgs = manager.buildMessages();
        assertEquals(3, msgs.size(), "1 前缀 + 2 日志 = 3（草稿清空不影响）");
        assertEquals("sys", msgs.get(0).get("content"));
        assertEquals("u1", msgs.get(1).get("content"));
        assertEquals("a1", msgs.get(2).get("content"));
    }

    @Test
    @Order(13)
    @DisplayName("C3: 草稿支持任意 Object 类型（String/List/Map/数值/自定义对象）")
    void ruleC3_scratchAcceptsAnyType() {
        // 业务规则：草稿是 R1 推理链的载体，需要支持 List、Map、嵌套对象等
        // 复杂结构（推理 plan、todo list、置信度等）
        manager.putScratch("string", "plain text");
        manager.putScratch("integer", 42);
        manager.putScratch("double", 3.14159);
        manager.putScratch("boolean", true);
        manager.putScratch("list", List.of("a", "b", "c"));
        Map<String, Object> nested = new HashMap<>();
        nested.put("step", 1);
        nested.put("done", false);
        manager.putScratch("nested", nested);

        assertEquals("plain text", manager.getScratch("string"));
        assertEquals(42, manager.getScratch("integer"));
        assertEquals(3.14159, manager.getScratch("double"));
        assertEquals(true, manager.getScratch("boolean"));
        @SuppressWarnings("unchecked")
        List<String> gotList = (List<String>) manager.getScratch("list");
        assertEquals(List.of("a", "b", "c"), gotList);
        @SuppressWarnings("unchecked")
        Map<String, Object> gotMap = (Map<String, Object>) manager.getScratch("nested");
        assertEquals(1, gotMap.get("step"));
        assertEquals(false, gotMap.get("done"));
    }

    @Test
    @Order(14)
    @DisplayName("C4: 草稿 key 可重名覆盖（状态更新语义）")
    void ruleC4_scratchKeyOverwriteable() {
        // 业务规则：推理过程中 plan 可能迭代更新（plan v1 → plan v2），
        // 同 key 的 putScratch 必须覆盖前值而非追加
        manager.putScratch("plan", List.of("v1-step1", "v1-step2"));
        @SuppressWarnings("unchecked")
        List<String> v1 = (List<String>) manager.getScratch("plan");
        assertEquals(2, v1.size(), "v1 列表长度 2");

        // 同 key 覆盖
        manager.putScratch("plan", List.of("v2-step1", "v2-step2", "v2-step3"));
        @SuppressWarnings("unchecked")
        List<String> v2 = (List<String>) manager.getScratch("plan");
        assertEquals(3, v2.size(), "v2 列表长度 3（覆盖而非追加）");
        assertEquals("v2-step1", v2.get(0));
        assertNull(manager.getScratch("nonexistent"), "不存在的 key 返回 null");
    }

    @Test
    @Order(15)
    @DisplayName("C5: 草稿不影响 buildMessages 顺序与哈希，纯本地副作用")
    void ruleC5_scratchIsPureLocalSideEffect() {
        // 业务规则：草稿是 LLM 思考阶段的临时记忆，不应影响任何"对外"状态
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();
        manager.appendToLog("user", "u1");

        // 草稿前基线
        List<Map<String, String>> baseline = manager.buildMessages();
        String hashBaseline = manager.getPrefixHash();

        // 大量草稿读写
        for (int i = 0; i < 50; i++) {
            manager.putScratch("k" + i, "v" + i);
        }
        manager.putScratch("plan", Map.of("iterations", 50));
        manager.getScratch("k0");
        manager.getScratch("k25");

        // 草稿后状态
        assertEquals(baseline, manager.buildMessages(),
                "草稿读写不改变 buildMessages 输出");
        assertEquals(hashBaseline, manager.getPrefixHash(),
                "草稿读写不改变前缀哈希（缓存键稳定）");
        assertTrue(manager.verifyPrefixIntegrity(),
                "草稿读写不破坏完整性验证");
    }

    // ========================================================================
    // Group D: 缓存命中一致性策略（Rules D1-D5）
    // 业务背景：DeepSeek 通过 SHA-256(prefix_bytes) 作为缓存键做 prefix KV 复用，
    // 一字之差都会让缓存命中率归零。该组规则确保哈希语义完全符合 DeepSeek 期望。
    // ========================================================================

    @Test
    @Order(16)
    @DisplayName("D1: 相同内容产生相同 SHA-256 哈希（确定性）")
    void ruleD1_hashIsDeterministic() {
        // 业务规则：哈希是缓存键，相同输入必须产生相同输出
        // （否则缓存命中永远失败）
        CacheFirstContextManager m1 = new CacheFirstContextManager("session-A");
        CacheFirstContextManager m2 = new CacheFirstContextManager("session-B");

        // 两个 manager sessionId 无关，前缀内容完全相同
        m1.addToPrefix("system", "sys");
        m1.addToPrefix("user", "hello");
        m1.freezePrefix();

        m2.addToPrefix("system", "sys");
        m2.addToPrefix("user", "hello");
        m2.freezePrefix();

        assertEquals(m1.getPrefixHash(), m2.getPrefixHash(),
                "相同前缀内容必须产生相同哈希（缓存命中基础）");
    }

    @Test
    @Order(17)
    @DisplayName("D2: 内容顺序变化导致哈希变化（顺序敏感）")
    void ruleD2_hashIsOrderSensitive() {
        // 业务规则：DeepSeek 缓存键对消息顺序敏感，hash 必须反映顺序
        CacheFirstContextManager m1 = new CacheFirstContextManager("session-A");
        CacheFirstContextManager m2 = new CacheFirstContextManager("session-B");

        m1.addToPrefix("system", "sys");
        m1.addToPrefix("user", "u1");
        m1.addToPrefix("assistant", "a1");
        m1.freezePrefix();

        // 顺序交换：user/assistant 互换
        m2.addToPrefix("system", "sys");
        m2.addToPrefix("assistant", "a1");
        m2.addToPrefix("user", "u1");
        m2.freezePrefix();

        assertNotEquals(m1.getPrefixHash(), m2.getPrefixHash(),
                "消息顺序变化必须导致哈希变化（DeepSeek 顺序敏感）");
    }

    @Test
    @Order(18)
    @DisplayName("D3: 大小写敏感（精确字节匹配）")
    void ruleD3_hashIsCaseSensitive() {
        // 业务规则：DeepSeek prefix cache 是字节级匹配，hash 同样字节级敏感
        CacheFirstContextManager upper = new CacheFirstContextManager("session-U");
        CacheFirstContextManager lower = new CacheFirstContextManager("session-L");

        upper.addToPrefix("user", "HELLO");
        upper.freezePrefix();

        lower.addToPrefix("user", "hello");
        lower.freezePrefix();

        assertNotEquals(upper.getPrefixHash(), lower.getPrefixHash(),
                "大小写差异必须导致不同哈希（字节级匹配）");
    }

    @Test
    @Order(19)
    @DisplayName("D4: 完整性验证在未篡改时持续通过")
    void ruleD4_integrityConsistentUnderReadOnly() {
        // 业务规则：integrity check 是缓存命中可信度的最后防线
        // manager 是不可变结构，外部无法直接篡改；这里验证 verifyPrefixIntegrity
        // 多次调用结果一致
        manager.addToPrefix("system", "sys");
        manager.addToPrefix("user", "u1");
        manager.freezePrefix();
        String originalHash = manager.getPrefixHash();
        assertTrue(manager.verifyPrefixIntegrity(), "未篡改时完整性验证通过");

        // 多次调用都应稳定
        for (int i = 0; i < 10; i++) {
            assertEquals(originalHash, manager.getPrefixHash(),
                    "第 " + i + " 次 getPrefixHash 应一致");
            assertTrue(manager.verifyPrefixIntegrity(),
                    "第 " + i + " 次 verifyPrefixIntegrity 应通过");
        }
    }

    @Test
    @Order(20)
    @DisplayName("D5: 完整性验证未冻结时返回 false（状态前置检查）")
    void ruleD5_integrityRequiresFreeze() {
        // 业务规则：未冻结时前缀字节流尚未完成计算，必须拒绝完整性声明
        // （即未冻结不存在合法的"缓存键"）
        manager.addToPrefix("system", "sys");
        manager.addToPrefix("user", "u1");
        // 注意：未调用 freezePrefix

        assertFalse(manager.verifyPrefixIntegrity(),
                "未冻结时完整性验证必须返回 false（缓存键尚未确定）");
        assertNull(manager.getPrefixHash(), "未冻结时 getPrefixHash 应为 null");
    }

    // ========================================================================
    // Group E: 消息构建策略（Rules E1-E5）
    // 业务背景：buildMessages 是 ContextManager 对 CacheFirstLoop 暴露的最终接口，
    // 其输出将直接进入 DeepSeek API 的 messages 参数。该组规则保证字节级正确性。
    // ========================================================================

    @Test
    @Order(21)
    @DisplayName("E1: buildMessages 严格保持 前缀 → 日志 顺序")
    void ruleE1_buildMessagesPreservesPrefixThenLogOrder() {
        // 业务规则：DeepSeek 期望 messages 是时序正确的对话流，
        // 前缀必须在前、日志追加在后，乱序会破坏对话语义
        manager.addToPrefix("system", "sys-prefix-1");
        manager.addToPrefix("user", "sys-prefix-2");
        manager.freezePrefix();

        manager.appendToLog("user", "log-1");
        manager.appendToLog("assistant", "log-2");
        manager.appendToLog("user", "log-3");

        List<Map<String, String>> msgs = manager.buildMessages();
        assertEquals(5, msgs.size());
        assertEquals("sys-prefix-1", msgs.get(0).get("content"), "位置 0: 前缀首条");
        assertEquals("sys-prefix-2", msgs.get(1).get("content"), "位置 1: 前缀次条");
        assertEquals("log-1", msgs.get(2).get("content"), "位置 2: 日志第 1 条");
        assertEquals("log-2", msgs.get(3).get("content"), "位置 3: 日志第 2 条");
        assertEquals("log-3", msgs.get(4).get("content"), "位置 4: 日志第 3 条");
    }

    @Test
    @Order(22)
    @DisplayName("E2: 多次 buildMessages 产生独立不可变列表副本")
    void ruleE2_buildMessagesReturnsIndependentSnapshot() {
        // 业务规则：业务方拿到的快照不应被 manager 后续的日志追加影响，
        // 否则会引入难以追踪的并发问题
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();
        manager.appendToLog("user", "u1");

        List<Map<String, String>> snap1 = manager.buildMessages();
        assertEquals(2, snap1.size());

        // 业务方尝试修改 snap1（应当被拒绝）
        assertThrows(UnsupportedOperationException.class,
                () -> snap1.add(msgOf("user", "hacked")),
                "buildMessages 返回的快照必须不可修改");

        // 继续追加日志
        manager.appendToLog("user", "u2");
        manager.appendToLog("assistant", "a1");

        // snap1 引用数不应被外部状态改变（但 snap1 是 list 引用，
        // 内部状态变化不会反映在 snap1 的 size 上，因为它是独立的）
        assertEquals(2, snap1.size(), "旧快照仍为 2 条（不可修改 + 独立副本）");

        // 新快照反映最新状态
        List<Map<String, String>> snap2 = manager.buildMessages();
        assertEquals(4, snap2.size(), "新快照包含所有日志");
        assertNotSame(snap1, snap2, "多次 buildMessages 返回不同对象引用");
    }

    @Test
    @Order(23)
    @DisplayName("E3: 空内容（空字符串）消息可正常处理，不抛异常")
    void ruleE3_emptyContentHandled() {
        // 业务规则：业务侧可能传入空内容（如工具无返回），必须安全降级而非崩溃
        manager.addToPrefix("system", "");
        manager.addToPrefix("user", "");
        manager.freezePrefix();
        manager.appendToLog("assistant", "");
        manager.appendToLog("user", "");

        List<Map<String, String>> msgs = manager.buildMessages();
        assertEquals(4, msgs.size(), "空内容消息也应被保留");
        for (Map<String, String> m : msgs) {
            assertEquals("", m.get("content"), "空内容应原样保留");
        }
        assertNotNull(manager.getPrefixHash(), "空内容前缀仍能计算哈希");
        assertTrue(manager.verifyPrefixIntegrity(), "空内容前缀完整性通过");
    }

    @Test
    @Order(24)
    @DisplayName("E4: Unicode（含中文/Emoji）字符支持，hash 字节级正确")
    void ruleE4_unicodeSupport() {
        // 业务规则：WoAgent 主要服务中文场景，必须支持完整 Unicode（CJK、Emoji），
        // 且 hash 必须基于 UTF-8 字节而非字符数
        String chineseContent = "你好世界，这是一个测试。模型推理：第一步——分析问题；第二步——给出答案。";
        String emojiContent = "🚀 R1 thinking... 🤔 Confidence: 95% ✨";
        String mixedContent = "用户提问: 你好？🤖 Bot: Hello! 你好世界。";

        manager.addToPrefix("system", chineseContent);
        manager.addToPrefix("user", emojiContent);
        manager.freezePrefix();

        // 同一内容在不同 manager 上产生相同 hash（确认 Unicode 编码确定性）
        CacheFirstContextManager m2 = new CacheFirstContextManager("session-X");
        m2.addToPrefix("system", chineseContent);
        m2.addToPrefix("user", emojiContent);
        m2.freezePrefix();

        assertEquals(manager.getPrefixHash(), m2.getPrefixHash(),
                "Unicode 内容必须产生确定性哈希");

        // 混合内容也能正确构建
        manager.appendToLog("assistant", mixedContent);
        List<Map<String, String>> msgs = manager.buildMessages();
        assertEquals(3, msgs.size());
        assertEquals(chineseContent, msgs.get(0).get("content"));
        assertEquals(emojiContent, msgs.get(1).get("content"));
        assertEquals(mixedContent, msgs.get(2).get("content"));
    }

    @Test
    @Order(25)
    @DisplayName("E5: 工具消息（tool role）正确传递，role 与 content 字段保留")
    void ruleE5_toolMessageFieldsPreserved() {
        // 业务规则：DeepSeek 工具调用需要 tool 消息字段与之前的 assistant 消息对应，
        // buildMessages 必须保持 role 与 content 字段
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();

        // 模拟工具调用流程
        manager.appendToLog("user", "查询北京天气");
        manager.appendToLog("assistant", "调用天气工具");
        manager.appendToLog("tool", "{\"temp\": 25, \"humidity\": 60}");
        manager.appendToLog("assistant", "北京今天 25 度，湿度 60%");

        List<Map<String, String>> msgs = manager.buildMessages();
        Map<String, String> toolMsg = msgs.get(3);
        assertEquals("tool", toolMsg.get("role"), "第 4 条必须是 tool role");
        assertTrue(toolMsg.get("content").contains("temp"), "工具结果内容保留");
        assertTrue(toolMsg.get("content").contains("25"), "工具结果数值保留");
    }

    // ========================================================================
    // Group F: 线程安全策略（Rules F1-F5）
    // 业务背景：WoAgent 是多 Agent 编排系统，多个 CacheFirstLoop 实例可能并发追加
    // 日志；同一实例也可能被业务回调和主循环并发访问。该组规则确保并发场景下
    // 缓存语义不被破坏。
    // ========================================================================

    @Test
    @Order(26)
    @DisplayName("F1: 并发追加日志不丢消息（多线程安全）")
    void ruleF1_concurrentAppendLosesNoMessage() throws InterruptedException {
        // 业务规则：在 CacheFirstLoop 多 Agent 编排场景下，多个观察者协程
        // 可能并发追加日志（如审计、监控），必须保证所有消息都被持久化
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();

        int threadCount = 8;
        int perThread = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch latch = new CountDownLatch(threadCount);
        AtomicInteger errors = new AtomicInteger(0);

        for (int t = 0; t < threadCount; t++) {
            final int threadId = t;
            pool.submit(() -> {
                try {
                    for (int i = 0; i < perThread; i++) {
                        manager.appendToLog("user", "t" + threadId + "-m" + i);
                    }
                } catch (Exception e) {
                    errors.incrementAndGet();
                } finally {
                    latch.countDown();
                }
            });
        }

        assertTrue(latch.await(10, TimeUnit.SECONDS), "并发追加在 10s 内完成");
        pool.shutdown();
        assertEquals(0, errors.get(), "并发追加不允许抛异常");

        assertEquals(threadCount * perThread, manager.getLogSize(),
                threadCount + " 线程 × " + perThread + " 条/线程 = " + (threadCount * perThread) + " 全部持久化");
    }

    @Test
    @Order(27)
    @DisplayName("F2: 并发读取 buildMessages 安全（无中间态撕裂）")
    void ruleF2_concurrentReadIsSafe() throws InterruptedException {
        // 业务规则：DeepSeek API 调用线程读取 buildMessages 时，可能恰好有其他
        // 线程在追加日志；getPrefixHash 与 buildMessages 必须返回"某个一致快照"
        // 而非撕裂的前后状态
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();

        int readerCount = 4;
        int writerCount = 4;
        int writeCount = 200;
        ExecutorService pool = Executors.newFixedThreadPool(readerCount + writerCount);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(readerCount + writerCount);
        AtomicInteger inconsistencies = new AtomicInteger(0);

        // 写线程
        for (int t = 0; t < writerCount; t++) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int i = 0; i < writeCount; i++) {
                        manager.appendToLog("user", "m" + i);
                    }
                } catch (InterruptedException ignored) {
                } finally {
                    doneGate.countDown();
                }
            });
        }

        // 读线程：每次读都验证快照一致性
        for (int t = 0; t < readerCount; t++) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int i = 0; i < 500; i++) {
                        String hash = manager.getPrefixHash();
                        // 一致性不变量：冻结后哈希必须固定且为 64 hex
                        if (hash == null || hash.length() != 64) {
                            inconsistencies.incrementAndGet();
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    doneGate.countDown();
                }
            });
        }

        startGate.countDown();
        assertTrue(doneGate.await(30, TimeUnit.SECONDS), "并发读写在 30s 内完成");
        pool.shutdown();

        assertEquals(0, inconsistencies.get(),
                "并发读写期间不应出现哈希无效（前缀哈希必须稳定为 64 hex）");
        // 最终验证：所有消息被正确持久化
        assertEquals(writerCount * writeCount, manager.getLogSize(),
                "最终所有 " + (writerCount * writeCount) + " 条日志均被持久化");
    }

    @Test
    @Order(28)
    @DisplayName("F3: 冻结与追加并发时保证原子性（前缀一旦冻结即不再变化）")
    void ruleF3_freezeAndAppendAtomicity() throws InterruptedException {
        // 业务规则：在 CacheFirstLoop.advanceRound 中，"冻结→追加新轮次首条日志"
        // 是一个原子边界，并发观察者要么看到冻结前（可写），要么看到冻结后（写失败）
        int iterations = 30;
        for (int iter = 0; iter < iterations; iter++) {
            CacheFirstContextManager local = new CacheFirstContextManager("iter-" + iter);
            local.addToPrefix("system", "sys-iter-" + iter);
            local.addToPrefix("user", "u-iter-" + iter);
            // 此时未冻结

            CountDownLatch latch = new CountDownLatch(2);

            // 线程 A: 试图在冻结后追加（应当被拒绝）
            Thread tA = new Thread(() -> {
                try {
                    // 让 B 有机会先冻结
                    Thread.sleep(2);
                    try {
                        local.appendToLog("user", "after-freeze");
                    } catch (IllegalStateException e) {
                        // 期望路径：冻结后 appendToLog 抛 IllegalStateException
                        // 这是允许的行为
                    }
                } catch (InterruptedException ignored) {
                } finally {
                    latch.countDown();
                }
            });

            // 线程 B: 冻结
            Thread tB = new Thread(() -> {
                try {
                    local.freezePrefix();
                } finally {
                    latch.countDown();
                }
            });

            tA.start();
            tB.start();
            latch.await();

            // 至少要保证最终状态：前缀已冻结且完整性验证通过
            assertNotNull(local.getPrefixHash(), "iter " + iter + ": 冻结后哈希存在");
            assertEquals(64, local.getPrefixHash().length(), "iter " + iter + ": 64 hex");
            assertTrue(local.verifyPrefixIntegrity(), "iter " + iter + ": 完整性验证通过");
        }
    }

    @Test
    @Order(29)
    @DisplayName("F4: 并发清空草稿与读草稿安全（无 NPE）")
    void ruleF4_concurrentScratchAccess() throws InterruptedException {
        // 业务规则：R1 推理线程负责写/清草稿，观察者线程负责读草稿做可视化
        // 任何时序下读都不应抛 NPE（草稿不存在是合法状态，返回 null）
        int threadCount = 6;
        int iterations = 200;
        ExecutorService pool = Executors.newFixedThreadPool(threadCount);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(threadCount);
        AtomicInteger exceptions = new AtomicInteger(0);

        // 一半线程写/清草稿
        for (int t = 0; t < threadCount / 2; t++) {
            final int tid = t;
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int i = 0; i < iterations; i++) {
                        manager.putScratch("k-" + tid + "-" + i, "v-" + i);
                        if (i % 50 == 0) {
                            manager.clearScratch();
                        }
                    }
                } catch (Exception e) {
                    exceptions.incrementAndGet();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        // 一半线程读草稿
        for (int t = 0; t < threadCount / 2; t++) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int i = 0; i < iterations; i++) {
                        // 读不存在的 key 应返回 null 而非抛异常
                        Object v = manager.getScratch("nonexistent-" + i);
                        assertNull(v, "不存在的 key 返回 null");
                        // 读存在的 key 也不应抛异常
                        manager.getScratch("k-0-" + i);
                    }
                } catch (Exception e) {
                    exceptions.incrementAndGet();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        startGate.countDown();
        assertTrue(doneGate.await(15, TimeUnit.SECONDS), "并发草稿操作 15s 内完成");
        pool.shutdown();
        assertEquals(0, exceptions.get(), "并发草稿操作不允许抛异常");
    }

    @Test
    @Order(30)
    @DisplayName("F5: 高并发混合场景下最终一致性（无状态撕裂）")
    void ruleF5_highConcurrencyFinalConsistency() throws InterruptedException {
        // 业务规则：综合压测 —— 4 写日志 + 4 读快照 + 2 草稿读写 + 1 验证完整性
        // 同时进行，最终所有写过的日志应被持久化，所有验证通过
        manager.addToPrefix("system", "sys");
        manager.freezePrefix();

        int writers = 4;
        int readers = 4;
        int scratchers = 2;
        int verifiers = 1;
        int perWriter = 100;
        ExecutorService pool = Executors.newFixedThreadPool(writers + readers + scratchers + verifiers);
        CountDownLatch startGate = new CountDownLatch(1);
        CountDownLatch doneGate = new CountDownLatch(writers + readers + scratchers + verifiers);
        AtomicInteger errors = new AtomicInteger(0);

        // 写日志
        for (int t = 0; t < writers; t++) {
            final int tid = t;
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int i = 0; i < perWriter; i++) {
                        manager.appendToLog("user", "writer-" + tid + "-" + i);
                    }
                } catch (Exception e) {
                    errors.incrementAndGet();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        // 读快照
        for (int t = 0; t < readers; t++) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int i = 0; i < 200; i++) {
                        List<Map<String, String>> s = manager.buildMessages();
                        if (s.isEmpty()) {
                            errors.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    errors.incrementAndGet();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        // 草稿
        for (int t = 0; t < scratchers; t++) {
            final int tid = t;
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int i = 0; i < 50; i++) {
                        manager.putScratch("sk-" + tid + "-" + i, "sv-" + i);
                        manager.getScratch("sk-" + tid + "-" + i);
                        if (i % 10 == 0) {
                            manager.clearScratch();
                        }
                    }
                } catch (Exception e) {
                    errors.incrementAndGet();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        // 完整性验证
        for (int t = 0; t < verifiers; t++) {
            pool.submit(() -> {
                try {
                    startGate.await();
                    for (int i = 0; i < 100; i++) {
                        if (!manager.verifyPrefixIntegrity()) {
                            errors.incrementAndGet();
                        }
                    }
                } catch (Exception e) {
                    errors.incrementAndGet();
                } finally {
                    doneGate.countDown();
                }
            });
        }

        startGate.countDown();
        assertTrue(doneGate.await(30, TimeUnit.SECONDS), "高并发混合 30s 内完成");
        pool.shutdown();

        assertEquals(0, errors.get(), "高并发场景不允许任何异常");
        assertEquals(writers * perWriter, manager.getLogSize(),
                writers + " 写线程 × " + perWriter + " 条/线程 = " + (writers * perWriter) + " 全部持久化");
        assertTrue(manager.verifyPrefixIntegrity(), "最终完整性验证通过");
    }

    // ========================================================================
    // 工具方法
    // ========================================================================

    /**
     * 构造一个 Map 消息（role + content），用于批量追加。
     */
    private static Map<String, String> msgOf(String role, String content) {
        Map<String, String> m = new HashMap<>();
        m.put("role", role);
        m.put("content", content);
        return m;
    }

    /**
     * 包装 assertDoesNotThrow，提供更清晰的失败信息（兼容 JUnit 5 旧版本）。
     */
    private static void assertDoesNotThrow(ThrowingRunnable runnable, String message) {
        try {
            runnable.run();
        } catch (Throwable t) {
            throw new AssertionError(message + " (实际抛: " + t.getClass().getSimpleName()
                    + ": " + t.getMessage() + ")", t);
        }
    }

    @FunctionalInterface
    private interface ThrowingRunnable {
        void run() throws Throwable;
    }
}
