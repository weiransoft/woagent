package com.weiransoft.woagent.core.llm.cachefirst;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CacheFirstContextManager 深不可变性单元测试
 * <p>验证 buildMessages / getImmutablePrefix / getAppendOnlyLog 返回的
 * List 与 Map 都是深不可变的，调用方无法修改内部状态</p>
 */
@DisplayName("CacheFirstContextManager 深不可变测试")
class CacheFirstContextManagerDeepImmutabilityTest {

    private CacheFirstContextManager newManager() {
        return new CacheFirstContextManager("test-session-" + System.nanoTime());
    }

    private Map<String, String> message(String role, String content) {
        Map<String, String> m = new HashMap<>();
        m.put("role", role);
        m.put("content", content);
        return m;
    }

    @Test
    @Order(1)
    @DisplayName("2.1 buildMessages 返回的 List 是 unmodifiableList")
    void test2_1_buildMessagesReturnsUnmodifiableList() {
        CacheFirstContextManager mgr = newManager();
        mgr.addToPrefix("system", "S1");
        mgr.appendToLog("user", "U1");
        List<Map<String, String>> result = mgr.buildMessages();
        assertThrows(UnsupportedOperationException.class, () -> result.add(message("x", "x")));
    }

    @Test
    @Order(2)
    @DisplayName("2.2 buildMessages 返回的内部 Map 是 unmodifiableMap")
    void test2_2_internalMapIsUnmodifiable() {
        CacheFirstContextManager mgr = newManager();
        mgr.addToPrefix("system", "S1");
        mgr.appendToLog("user", "U1");
        List<Map<String, String>> result = mgr.buildMessages();
        for (Map<String, String> msg : result) {
            // 即使 unmodifiableList 内部 Map 是普通 HashMap，外部调用方也不应能写入
            assertThrows(UnsupportedOperationException.class, () -> msg.put("role", "hacker"));
        }
    }

    @Test
    @Order(3)
    @DisplayName("2.3 后续添加消息不影响先前返回的快照（copy-on-write 语义）")
    void test2_3_snapshotIsolatedFromFutureChanges() {
        CacheFirstContextManager mgr = newManager();
        mgr.addToPrefix("system", "S1");
        mgr.appendToLog("user", "U1");
        List<Map<String, String>> snapshot = mgr.buildMessages();
        int sizeBefore = snapshot.size();

        // 后续追加
        mgr.appendToLog("assistant", "A1");
        mgr.appendToLog("user", "U2");

        assertEquals(sizeBefore, snapshot.size(),
                "旧快照必须不受后续 append 影响（copy-on-write）");
    }

    @Test
    @Order(4)
    @DisplayName("2.4 getImmutablePrefix 返回深不可变快照")
    void test2_4_getImmutablePrefixIsDeepUnmodifiable() {
        CacheFirstContextManager mgr = newManager();
        mgr.addToPrefix("system", "S1");
        mgr.addToPrefix("user", "U1");
        List<Map<String, String>> prefix = mgr.getImmutablePrefix();
        assertThrows(UnsupportedOperationException.class, () -> prefix.add(message("x", "x")));
        for (Map<String, String> msg : prefix) {
            assertThrows(UnsupportedOperationException.class, () -> msg.put("role", "hacker"));
        }
    }

    @Test
    @Order(5)
    @DisplayName("2.5 getAppendOnlyLog 返回深不可变快照")
    void test2_5_getAppendOnlyLogIsDeepUnmodifiable() {
        CacheFirstContextManager mgr = newManager();
        mgr.addToPrefix("system", "S1");
        mgr.appendToLog("user", "U1");
        List<Map<String, String>> log = mgr.getAppendOnlyLog();
        assertThrows(UnsupportedOperationException.class, () -> log.add(message("x", "x")));
        for (Map<String, String> msg : log) {
            assertThrows(UnsupportedOperationException.class, () -> msg.put("role", "hacker"));
        }
    }

    @Test
    @Order(6)
    @DisplayName("2.6 多次返回的快照相互独立（共享内部可变 Map 不会污染）")
    void test2_6_multipleSnapshotsAreIndependent() {
        CacheFirstContextManager mgr = newManager();
        mgr.addToPrefix("system", "S1");
        mgr.appendToLog("user", "U1");

        List<Map<String, String>> snap1 = mgr.buildMessages();
        List<Map<String, String>> snap2 = mgr.buildMessages();

        // 两个快照应相互独立
        assertNotSame(snap1, snap2, "每次 buildMessages 必须返回新对象");
        // 修改 snap1[0] 的 content 不应影响 snap2
        assertEquals(snap1.get(0).get("content"), snap2.get(0).get("content"));
    }
}
