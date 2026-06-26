package com.weiransoft.woagent.business.swarm.reasoning;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * ReActEngine 单元测试
 *
 * 主要测试内部类的创建和行为
 */
@SuppressWarnings("deprecation")
class ReActEngineTest {

    @Test
    @DisplayName("测试 ThoughtResult.finished 创建已完成状态")
    void testThoughtResultFinished() {
        ReActEngine.ThoughtResult result = ReActEngine.ThoughtResult.finished("思考完成", "最终答案");

        assertTrue(result.isFinished());
        assertFalse(result.isError());
        assertEquals("思考完成", result.getThought());
        assertEquals("最终答案", result.getFinalAnswer());
        assertNull(result.getAction());
        assertNull(result.getActionInput());
    }

    @Test
    @DisplayName("测试 ThoughtResult.continue_ 创建继续状态")
    void testThoughtResultContinue() {
        ReActEngine.ThoughtResult result = ReActEngine.ThoughtResult.continue_("需要继续", "tool_name", "{}");

        assertFalse(result.isFinished());
        assertFalse(result.isError());
        assertEquals("需要继续", result.getThought());
        assertEquals("tool_name", result.getAction());
        assertEquals("{}", result.getActionInput());
        assertNull(result.getFinalAnswer());
    }

    @Test
    @DisplayName("测试 ThoughtResult.error 创建错误状态")
    void testThoughtResultError() {
        ReActEngine.ThoughtResult result = ReActEngine.ThoughtResult.error("发生错误");

        assertFalse(result.isFinished());
        assertTrue(result.isError());
        assertEquals("发生错误", result.getErrorMessage());
        assertNull(result.getThought());
    }

    @Test
    @DisplayName("测试 ActionResult.success 创建成功状态")
    void testActionResultSuccess() {
        ReActEngine.ActionResult result = ReActEngine.ActionResult.success("执行成功");

        assertTrue(result.isSuccess());
        assertFalse(result.isError());
        assertEquals("执行成功", result.getResult());
        assertNull(result.getError());
    }

    @Test
    @DisplayName("测试 ActionResult.error 创建错误状态")
    void testActionResultError() {
        ReActEngine.ActionResult result = ReActEngine.ActionResult.error("执行失败");

        assertFalse(result.isSuccess());
        assertTrue(result.isError());
        assertNull(result.getResult());
        assertEquals("执行失败", result.getError());
    }

    @Test
    @DisplayName("测试 ReActContext 基本操作")
    void testReActContext() {
        ReActEngine.ReActContext context = new ReActEngine.ReActContext();

        assertFalse(context.hasHistory());
        assertFalse(context.hasObservations());

        context.appendHistory("user", "用户消息");
        context.appendObservation("观察结果");

        assertTrue(context.hasHistory());
        assertTrue(context.hasObservations());
        assertTrue(context.getHistoryString().contains("user"));
        assertTrue(context.getObservationsString().contains("观察结果"));

        context.setMetadata("key", "value");
        assertEquals("value", context.getMetadata("key"));
    }

    @Test
    @DisplayName("测试 ReActStep toString 方法")
    void testReActStepToString() {
        ReActEngine.ReActStep step = new ReActEngine.ReActStep(
            1, "这是思考", "tool_name", "结果", "观察"
        );

        String str = step.toString();
        assertTrue(str.contains("Step 1"));
        assertTrue(str.contains("tool_name"));
    }

    @Test
    @DisplayName("测试 ReActResult 基本属性")
    void testReActResult() {
        ReActEngine.ReActStep step = new ReActEngine.ReActStep(
            1, "思考", "action", "结果", "观察"
        );
        List<ReActEngine.ReActStep> steps = Arrays.asList(step);

        ReActEngine.ReActResult result = new ReActEngine.ReActResult(
            steps, true, "最终答案", 1
        );

        assertEquals(1, result.getTotalSteps());
        assertTrue(result.isFinished());
        assertEquals("最终答案", result.getFinalAnswer());
        assertEquals(1, result.getSteps().size());
    }

    @Test
    @DisplayName("测试 ReActResult.getSummary")
    void testReActResultGetSummary() {
        ReActEngine.ReActStep step = new ReActEngine.ReActStep(
            1, "思考", "action", "结果", "观察"
        );
        List<ReActEngine.ReActStep> steps = Arrays.asList(step);

        ReActEngine.ReActResult result = new ReActEngine.ReActResult(
            steps, true, "最终答案", 1
        );

        String summary = result.getSummary();
        assertTrue(summary.contains("steps=1"));
        assertTrue(summary.contains("finished=true"));
    }

    @Test
    @DisplayName("测试 ReActContext 空值处理")
    void testReActContextNullHandling() {
        ReActEngine.ReActContext context = new ReActEngine.ReActContext();

        assertNull(context.getMetadata("nonexistent"));
        assertFalse(context.hasHistory());
        assertFalse(context.hasObservations());
        assertEquals("", context.getHistoryString());
        assertEquals("", context.getObservationsString());
    }

    @Test
    @DisplayName("测试 ReActStep 包含步骤信息")
    void testReActStepContainsStepInfo() {
        ReActEngine.ReActStep step = new ReActEngine.ReActStep(
            1, "这是思考", "tool_name", "结果", "观察"
        );

        String str = step.toString();
        assertTrue(str.contains("Step"));
        assertTrue(str.contains("1"));
    }

    @Test
    @DisplayName("测试 ActionResult 获取错误信息")
    void testActionResultGetError() {
        ReActEngine.ActionResult errorResult = ReActEngine.ActionResult.error("错误信息");
        assertEquals("错误信息", errorResult.getError());

        ReActEngine.ActionResult successResult = ReActEngine.ActionResult.success("成功");
        assertNull(successResult.getError());
    }

    @Test
    @DisplayName("测试 ThoughtResult 获取各属性")
    void testThoughtResultGetters() {
        ReActEngine.ThoughtResult result = ReActEngine.ThoughtResult.continue_("思考", "动作", "输入");

        assertEquals("思考", result.getThought());
        assertEquals("动作", result.getAction());
        assertEquals("输入", result.getActionInput());
        assertFalse(result.isFinished());
        assertFalse(result.isError());
    }

    @Test
    @DisplayName("测试 ThoughtResult finished 状态下的属性")
    void testThoughtResultFinishedGetters() {
        ReActEngine.ThoughtResult result = ReActEngine.ThoughtResult.finished("思考", "答案");

        assertEquals("思考", result.getThought());
        assertEquals("答案", result.getFinalAnswer());
        assertTrue(result.isFinished());
    }
}