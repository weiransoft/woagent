package com.weiransoft.woagent.business.cybernetics.loop;

import com.weiransoft.woagent.core.agent.AgentTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Cybernetics 闭环 HookContext 单元测试
 *
 * 覆盖：
 * 1. 构造与默认字段
 * 2. 阶段标记与计数
 * 3. 复杂度裁剪（1-10）
 * 4. 属性读写
 * 5. elapsedMs 计算
 * 6. 违规项累加
 * 7. toString
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
class HookContextTest {

    private HookContext context;

    @BeforeEach
    void setUp() {
        AgentTask task = new AgentTask();
        task.setTaskId("task-1");
        task.setTaskDescription("测试任务");
        context = HookContext.start("agent-1", task, null);
    }

    @Test
    @DisplayName("构造时默认值正确")
    void testDefaults() {
        assertNotNull(context.getExecutionId(), "executionId 应自动生成");
        assertEquals("agent-1", context.getAgentId());
        assertEquals("task-1", context.getTaskId());
        assertEquals("测试任务", context.getInput());
        assertEquals(-1, context.getComplexity(), "未评估时复杂度为 -1");
        assertEquals("none", context.getStrategy(), "默认策略为 none");
        assertNotNull(context.getConfig(), "config 应非空（即使传入 null）");
        assertNotNull(context.getParameterAdjustments());
        assertNotNull(context.getViolations());
        assertTrue(context.getViolations().isEmpty());
    }

    @Test
    @DisplayName("静态工厂方法 start 应返回实例")
    void testStartFactory() {
        AgentTask task = new AgentTask();
        task.setTaskId("task-2");
        HookContext ctx = HookContext.start("agent-x", task, null);
        assertNotNull(ctx);
        assertEquals("agent-x", ctx.getAgentId());
        assertEquals("task-2", ctx.getTaskId());
    }

    @Test
    @DisplayName("setComplexity 应裁剪到 1-10")
    void testComplexityClamp() {
        context.setComplexity(100);
        assertEquals(10, context.getComplexity());

        context.setComplexity(-5);
        assertEquals(1, context.getComplexity());

        context.setComplexity(7);
        assertEquals(7, context.getComplexity());
    }

    @Test
    @DisplayName("markPhaseStart 应累计阶段调用次数")
    void testMarkPhaseStart() {
        context.markPhaseStart(HookPhase.PRE_TASK);
        context.markPhaseStart(HookPhase.PRE_TASK);
        context.markPhaseStart(HookPhase.POST_DECISION);
        assertEquals(2, context.getPhaseInvocationCount().get(HookPhase.PRE_TASK));
        assertEquals(1, context.getPhaseInvocationCount().get(HookPhase.POST_DECISION));
        assertNotNull(context.getPhaseStartNanos().get(HookPhase.PRE_TASK));
    }

    @Test
    @DisplayName("markCompleted 后 elapsedMs 应为非负数")
    void testMarkCompleted() {
        long before = System.nanoTime();
        context.markCompleted();
        long elapsed = context.elapsedMs();
        assertTrue(elapsed >= 0, "elapsedMs 应为非负");
        assertTrue(context.getEndNanos() >= before);
    }

    @Test
    @DisplayName("属性读写应正常")
    void testAttributeGetSet() {
        context.setAttribute("foo", "bar");
        assertEquals("bar", context.<String>getAttribute("foo"));
        // 不存在的 key 返回 null
        assertNull(context.getAttribute("not_exist"));
    }

    @Test
    @DisplayName("addViolation 应累加违规项")
    void testAddViolation() {
        context.addViolation("v1");
        context.addViolation("v2");
        context.addViolation(null); // null 不应加入
        assertEquals(2, context.getViolations().size());
        assertEquals("v1", context.getViolations().get(0));
        assertEquals("v2", context.getViolations().get(1));
    }

    @Test
    @DisplayName("setInput / setOutput / setError 应能覆盖")
    void testSetters() {
        context.setInput("新输入");
        context.setOutput("输出");
        context.setError(new RuntimeException("err"));
        assertEquals("新输入", context.getInput());
        assertEquals("输出", context.getOutput());
        assertNotNull(context.getError());
    }

    @Test
    @DisplayName("toString 应包含关键字段")
    void testToStringContainsKeyFields() {
        String s = context.toString();
        assertTrue(s.contains("HookContext"));
        assertTrue(s.contains("agentId"));
        assertTrue(s.contains("taskId"));
    }

    @Test
    @DisplayName("null task 时构造不应抛 NPE")
    void testNullTask() {
        HookContext ctx = HookContext.start("agent-2", null, null);
        assertEquals("unknown", ctx.getTaskId());
        assertNull(ctx.getInput());
    }
}
