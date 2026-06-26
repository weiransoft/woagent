package com.weiransoft.woagent.core.evolution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Mutator单元测试
 *
 * 测试变异器的各种变异策略和功能。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
class MutatorTest {

    private Mutator mutator;

    @BeforeEach
    void setUp() {
        mutator = new Mutator(0.1, 0.2);
    }

    @Test
    @DisplayName("测试变异率设置")
    void testSetMutationRate() {
        mutator.setMutationRate(0.15);
        assertEquals(0.15, mutator.getMutationRate(), 0.001);
    }

    @Test
    @DisplayName("测试变异幅度设置")
    void testSetMutationMagnitude() {
        mutator.setMutationMagnitude(0.25);
        assertEquals(0.25, mutator.getMutationMagnitude(), 0.001);
    }

    @Test
    @DisplayName("测试无效变异率设置")
    void testInvalidMutationRate() {
        mutator.setMutationRate(1.5);
        assertEquals(0.1, mutator.getMutationRate(), 0.001);
    }

    @Test
    @DisplayName("测试Prompt组件变异")
    void testMutatePrompt() {
        PromptComponent component = new PromptComponent("prompt-1");
        component.setContent("This is a test prompt with multiple lines\nLine 2\nLine 3");
        component.setDescription("Test prompt");

        AgentCodeComponent mutated = mutator.mutate(component);

        assertNotNull(mutated);
        assertEquals(AgentCodeComponent.ComponentType.PROMPT, mutated.getComponentType());
    }

    @Test
    @DisplayName("测试Tool组件变异")
    void testMutateTool() {
        ToolComponent component = new ToolComponent("TestTool", "Test tool description");
        component.setContent("Execute a command with parameters");

        AgentCodeComponent mutated = mutator.mutate(component);

        assertNotNull(mutated);
        assertEquals(AgentCodeComponent.ComponentType.TOOL, mutated.getComponentType());
    }

    @Test
    @DisplayName("测试Strategy组件变异")
    void testMutateStrategy() {
        StrategyComponent component = new StrategyComponent("RecursiveStrategy", StrategyComponent.StrategyType.RECURSIVE);
        component.setContent("Use recursive approach for problem solving");
        component.setDescription("Test strategy");

        AgentCodeComponent mutated = mutator.mutate(component);

        assertNotNull(mutated);
        assertEquals(AgentCodeComponent.ComponentType.STRATEGY, mutated.getComponentType());
    }

    @Test
    @DisplayName("测试Workflow组件变异")
    void testMutateWorkflow() {
        WorkflowComponent.WorkflowStep step1 = new WorkflowComponent.WorkflowStep("1", "Analyze", "Analyze the problem");
        WorkflowComponent.WorkflowStep step2 = new WorkflowComponent.WorkflowStep("2", "Execute", "Execute the solution");
        WorkflowComponent component = new WorkflowComponent("TestWorkflow", List.of(step1, step2));

        AgentCodeComponent mutated = mutator.mutate(component);

        assertNotNull(mutated);
        assertEquals(AgentCodeComponent.ComponentType.WORKFLOW, mutated.getComponentType());
    }

    @Test
    @DisplayName("测试空组件变异")
    void testMutateEmptyComponent() {
        PromptComponent component = new PromptComponent("prompt-1");
        component.setContent("");

        AgentCodeComponent mutated = mutator.mutate(component);

        assertNotNull(mutated);
    }

    @Test
    @DisplayName("测试null组件变异应抛异常")
    void testMutateNullComponent() {
        assertThrows(IllegalArgumentException.class, () -> {
            mutator.mutate(null);
        });
    }

    @Test
    @DisplayName("测试交叉变异")
    void testCrossover() {
        PromptComponent component1 = new PromptComponent("First prompt content\nWith multiple lines");

        PromptComponent component2 = new PromptComponent("Second prompt content\nAlso with lines");

        AgentCodeComponent crossed = mutator.crossover(component1, component2);

        assertNotNull(crossed);
        assertEquals(component1.getComponentType(), crossed.getComponentType());
    }

    @Test
    @DisplayName("测试交叉变异类型不匹配应抛异常")
    void testCrossoverTypeMismatch() {
        PromptComponent component1 = new PromptComponent("Prompt content");

        ToolComponent component2 = new ToolComponent("ToolName", "Tool description");

        assertThrows(IllegalArgumentException.class, () -> {
            mutator.crossover(component1, component2);
        });
    }

    @Test
    @DisplayName("测试null组件交叉变异应抛异常")
    void testCrossoverNullComponent() {
        PromptComponent component = new PromptComponent("Content");

        assertThrows(IllegalArgumentException.class, () -> {
            mutator.crossover(null, component);
        });
    }

    @Test
    @DisplayName("测试批量变异")
    void testMutateBatch() {
        PromptComponent component1 = new PromptComponent("First prompt");

        PromptComponent component2 = new PromptComponent("Second prompt");

        List<AgentCodeComponent> originals = List.of(component1, component2);

        List<AgentCodeComponent> mutated = mutator.mutateBatch(originals, 5);

        assertEquals(5, mutated.size());
    }

    @Test
    @DisplayName("测试空列表批量变异")
    void testMutateEmptyBatch() {
        List<AgentCodeComponent> mutated = mutator.mutateBatch(List.of(), 5);
        assertTrue(mutated.isEmpty());
    }

    @Test
    @DisplayName("测试MutationResult封装")
    void testMutationResult() {
        PromptComponent component = new PromptComponent("prompt-1");
        component.setContent("Test content for mutation result");

        AgentCodeComponent mutated = mutator.mutate(component);

        Mutator.MutationResult result = new Mutator.MutationResult(
                component, mutated, "test", 100);

        assertEquals(component, result.getOriginal());
        assertEquals(mutated, result.getMutated());
        assertEquals("test", result.getMutationType());
        assertEquals(100, result.getDurationMs());
        assertTrue(result.getChangeRatio() >= 0);
    }
}
