package com.weiransoft.woagent.business.cybernetics.loop;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cybernetics 闭环 HookOutcome 单元测试
 *
 * 覆盖：
 * 1. 工厂方法（continueOk / continueWith / skip / abort / failure）
 * 2. withDuration 不可变性
 * 3. data 不可变 Map
 * 4. toString 不抛异常
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class HookOutcomeTest {

    @Test
    @DisplayName("continueOk - 默认成功")
    void testContinueOk() {
        HookOutcome o = HookOutcome.continueOk();
        assertTrue(o.isSuccess());
        assertFalse(o.isAbort());
        assertNull(o.getAbortReason());
        assertNull(o.getError());
        assertTrue(o.getData().isEmpty());
        assertEquals(0L, o.getDurationMs());
    }

    @Test
    @DisplayName("continueWith - 带数据成功")
    void testContinueWith() {
        Map<String, Object> data = new HashMap<>();
        data.put("k1", "v1");
        HookOutcome o = HookOutcome.continueWith(data);
        assertTrue(o.isSuccess());
        assertFalse(o.isAbort());
        assertEquals("v1", o.<String>getData("k1"));
    }

    @Test
    @DisplayName("skip - 等同 continueOk")
    void testSkip() {
        HookOutcome o = HookOutcome.skip();
        assertTrue(o.isSuccess());
        assertFalse(o.isAbort());
    }

    @Test
    @DisplayName("abort - 中断主循环")
    void testAbort() {
        HookOutcome o = HookOutcome.abort("输入为空");
        assertFalse(o.isSuccess());
        assertTrue(o.isAbort());
        assertEquals("输入为空", o.getAbortReason());
    }

    @Test
    @DisplayName("failure - 不中断（失败隔离）")
    void testFailureWithThrowable() {
        RuntimeException ex = new RuntimeException("boom");
        HookOutcome o = HookOutcome.failure(ex);
        assertFalse(o.isSuccess());
        assertFalse(o.isAbort(), "failure 不应 abort");
        assertEquals(ex, o.getError());
    }

    @Test
    @DisplayName("failure - 带 reason 字符串")
    void testFailureWithReason() {
        HookOutcome o = HookOutcome.failure("失败原因");
        assertFalse(o.isSuccess());
        assertFalse(o.isAbort());
    }

    @Test
    @DisplayName("withDuration - 不可变副本")
    void testWithDuration() {
        HookOutcome o1 = HookOutcome.continueOk();
        HookOutcome o2 = o1.withDuration(123L);
        assertEquals(0L, o1.getDurationMs(), "原对象不应被修改");
        assertEquals(123L, o2.getDurationMs());
        assertTrue(o2.isSuccess());
    }

    @Test
    @DisplayName("data 应为只读 Map")
    void testDataUnmodifiable() {
        Map<String, Object> input = new HashMap<>();
        input.put("a", 1);
        HookOutcome o = HookOutcome.continueWith(input);
        // 验证返回的 data 是只读
        assertThrows(UnsupportedOperationException.class,
                () -> o.getData().put("b", 2));
    }

    @Test
    @DisplayName("null data 应转为空 Map")
    void testNullData() {
        HookOutcome o = HookOutcome.continueWith(null);
        assertNotNull(o.getData());
        assertTrue(o.getData().isEmpty());
    }

    @Test
    @DisplayName("toString 不抛异常")
    void testToString() {
        HookOutcome o = HookOutcome.abort("X");
        String s = o.toString();
        assertNotNull(s);
        assertTrue(s.contains("HookOutcome"));
    }

    @Test
    @DisplayName("Builder - 完整构建")
    void testBuilder() {
        HookOutcome o = HookOutcome.builder()
                .success(false)
                .abort("中断")
                .data("key", "value")
                .durationMs(50L)
                .build();
        assertFalse(o.isSuccess());
        assertTrue(o.isAbort());
        assertEquals("中断", o.getAbortReason());
        assertEquals("value", o.<String>getData("key"));
        assertEquals(50L, o.getDurationMs());
    }

    @Test
    @DisplayName("Builder - error 会自动设置 success=false")
    void testBuilderErrorAutoSuccessFalse() {
        HookOutcome o = HookOutcome.builder()
                .success(true)
                .error(new RuntimeException("x"))
                .build();
        assertFalse(o.isSuccess());
        assertNotNull(o.getError());
    }
}
