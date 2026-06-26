package com.weiransoft.woagent.business.cybernetics.loop;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cybernetics 闭环 HookPhase 单元测试
 *
 * 覆盖：
 * 1. 7 个阶段全部定义
 * 2. code 与 description 字段
 * 3. toString 返回 code
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class HookPhaseTest {

    @Test
    @DisplayName("应定义 7 个标准阶段")
    void testPhaseCount() {
        assertEquals(7, HookPhase.values().length);
    }

    @Test
    @DisplayName("每个阶段都有 code 和 description")
    void testAllPhasesHaveCodeAndDescription() {
        for (HookPhase phase : HookPhase.values()) {
            assertNotNull(phase.getCode(), phase + " 应有 code");
            assertFalse(phase.getCode().isEmpty(), phase + " 的 code 不应为空");
            assertNotNull(phase.getDescription(), phase + " 应有 description");
            assertFalse(phase.getDescription().isEmpty(), phase + " 的 description 不应为空");
        }
    }

    @Test
    @DisplayName("toString 返回 code")
    void testToString() {
        assertEquals("pre_task", HookPhase.PRE_TASK.toString());
        assertEquals("pre_decision", HookPhase.PRE_DECISION.toString());
        assertEquals("post_decision", HookPhase.POST_DECISION.toString());
        assertEquals("pre_action", HookPhase.PRE_ACTION.toString());
        assertEquals("post_action", HookPhase.POST_ACTION.toString());
        assertEquals("failure", HookPhase.FAILURE.toString());
        assertEquals("completion", HookPhase.COMPLETION.toString());
    }

    @Test
    @DisplayName("code 唯一性")
    void testCodeUniqueness() {
        java.util.Set<String> codes = new java.util.HashSet<>();
        for (HookPhase phase : HookPhase.values()) {
            assertTrue(codes.add(phase.getCode()), "code 重复: " + phase.getCode());
        }
    }
}
