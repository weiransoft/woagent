package com.weiransoft.woagent.core.evolution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Evaluator单元测试
 *
 * 测试评估器的多维度评估功能。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
class EvaluatorTest {

    private Evaluator evaluator;

    @BeforeEach
    void setUp() {
        evaluator = new Evaluator(0.4, 0.3, 0.3);
    }

    @Test
    @DisplayName("测试权重设置")
    void testSetWeights() {
        evaluator.setWeights(0.5, 0.25, 0.25);

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .build();

        PromptComponent component = new PromptComponent("Test prompt");
        Evaluator.EvaluationResult result = evaluator.evaluate(component, context);

        assertNotNull(result);
        assertTrue(result.getOverallScore() >= 0 && result.getOverallScore() <= 100);
    }

    @Test
    @DisplayName("测试评估Prompt组件")
    void testEvaluatePrompt() {
        PromptComponent component = new PromptComponent("Please think step by step and provide examples");
        component.setDescription("Test prompt with steps");

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .historicalScore(50.0)
                .build();

        Evaluator.EvaluationResult result = evaluator.evaluate(component, context);

        assertNotNull(result);
        assertEquals(component.getComponentId(), result.getComponentId());
        assertTrue(result.getOverallScore() >= 0);
        assertTrue(result.getPerformanceScore() >= 0);
        assertTrue(result.getEfficiencyScore() >= 0);
        assertTrue(result.getStabilityScore() >= 0);
    }

    @Test
    @DisplayName("测试评估Tool组件")
    void testEvaluateTool() {
        ToolComponent component = new ToolComponent("SearchTool", "Search for information");
        component.setContent("Execute search with parameters");

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .executionTimeMs(100L)
                .build();

        Evaluator.EvaluationResult result = evaluator.evaluate(component, context);

        assertNotNull(result);
        assertEquals(component.getComponentId(), result.getComponentId());
    }

    @Test
    @DisplayName("测试评估Strategy组件")
    void testEvaluateStrategy() {
        StrategyComponent component = new StrategyComponent("AdaptiveStrategy",
                StrategyComponent.StrategyType.ADAPTIVE);
        component.setContent("Use adaptive recursive approach");

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .build();

        Evaluator.EvaluationResult result = evaluator.evaluate(component, context);

        assertNotNull(result);
        assertEquals(component.getComponentId(), result.getComponentId());
    }

    @Test
    @DisplayName("测试评估Workflow组件")
    void testEvaluateWorkflow() {
        WorkflowComponent.WorkflowStep step1 = new WorkflowComponent.WorkflowStep("1", "Analyze", "Analyze");
        WorkflowComponent.WorkflowStep step2 = new WorkflowComponent.WorkflowStep("2", "Execute", "Execute");
        WorkflowComponent component = new WorkflowComponent("TestWorkflow", List.of(step1, step2));

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .errorRate(0.02)
                .build();

        Evaluator.EvaluationResult result = evaluator.evaluate(component, context);

        assertNotNull(result);
        assertEquals(component.getComponentId(), result.getComponentId());
    }

    @Test
    @DisplayName("测试评估空组件应抛异常")
    void testEvaluateNullComponent() {
        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .build();

        assertThrows(IllegalArgumentException.class, () -> {
            evaluator.evaluate(null, context);
        });
    }

    @Test
    @DisplayName("测试批量评估")
    void testEvaluateBatch() {
        PromptComponent component1 = new PromptComponent("First prompt");
        PromptComponent component2 = new PromptComponent("Second prompt");
        List<AgentCodeComponent> components = List.of(component1, component2);

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .build();

        List<Evaluator.EvaluationResult> results = evaluator.evaluateBatch(components, context);

        assertEquals(2, results.size());
        assertNotNull(results.get(0));
        assertNotNull(results.get(1));
    }

    @Test
    @DisplayName("测试批量评估空列表")
    void testEvaluateEmptyBatch() {
        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .build();

        List<Evaluator.EvaluationResult> results = evaluator.evaluateBatch(List.of(), context);

        assertTrue(results.isEmpty());
    }

    @Test
    @DisplayName("测试评估上下文构建器")
    void testEvaluationContextBuilder() {
        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .agentId("agent-1")
                .historicalScore(75.0)
                .executionTimeMs(500L)
                .errorRate(0.05)
                .successCount(95)
                .totalCount(100)
                .build();

        assertEquals("task-1", context.getTaskId());
        assertEquals("agent-1", context.getAgentId());
        assertEquals(75.0, context.getHistoricalScore());
        assertEquals(500L, context.getExecutionTimeMs());
        assertEquals(0.05, context.getErrorRate());
        assertEquals(95, context.getSuccessCount());
        assertEquals(100, context.getTotalCount());
    }

    @Test
    @DisplayName("测试评估历史")
    void testEvaluationHistory() {
        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .build();

        PromptComponent component = new PromptComponent("Test prompt");
        evaluator.evaluate(component, context);

        List<Evaluator.EvaluationRecord> history = evaluator.getEvaluationHistory();

        assertFalse(history.isEmpty());
    }

    @Test
    @DisplayName("测试评估历史统计")
    void testHistoryStatistics() {
        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .build();

        PromptComponent component = new PromptComponent("Test prompt");
        evaluator.evaluate(component, context);

        var stats = evaluator.getHistoryStatistics();

        assertNotNull(stats);
        assertEquals(1, stats.get("totalEvaluations"));
        assertTrue((Double) stats.get("averageScore") >= 0);
        assertTrue((Double) stats.get("maxScore") >= 0);
    }

    @Test
    @DisplayName("测试评估结果摘要")
    void testEvaluationResultSummary() {
        Evaluator.EvaluationResult result = new Evaluator.EvaluationResult(
                "component-1",
                85.5,
                90.0,
                80.0,
                86.5,
                100L
        );

        String summary = result.toSummary();

        assertNotNull(summary);
        assertTrue(summary.contains("component-1"));
        assertTrue(summary.contains("85.5"));
    }

    @Test
    @DisplayName("测试评估记录")
    void testEvaluationRecord() {
        Evaluator.EvaluationRecord record = new Evaluator.EvaluationRecord(
                "component-1",
                AgentCodeComponent.ComponentType.PROMPT,
                85.5,
                new java.util.Date(),
                "task-1"
        );

        assertEquals("component-1", record.getComponentId());
        assertEquals(AgentCodeComponent.ComponentType.PROMPT, record.getComponentType());
        assertEquals(85.5, record.getScore());
        assertEquals("task-1", record.getTaskId());
    }

    @Test
    @DisplayName("测试高错误率评估")
    void testHighErrorRateEvaluation() {
        PromptComponent component = new PromptComponent("Test prompt");

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .errorRate(0.15)
                .build();

        Evaluator.EvaluationResult result = evaluator.evaluate(component, context);

        assertNotNull(result);
        assertTrue(result.getStabilityScore() < 70);
    }

    @Test
    @DisplayName("测试高成功率评估")
    void testHighSuccessRateEvaluation() {
        PromptComponent component = new PromptComponent("Test prompt");

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("task-1")
                .successCount(99)
                .totalCount(100)
                .build();

        Evaluator.EvaluationResult result = evaluator.evaluate(component, context);

        assertNotNull(result);
        assertTrue(result.getStabilityScore() >= 50);
    }
}
