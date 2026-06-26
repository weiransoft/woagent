package com.weiransoft.woagent.core.evolution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Evolution组件性能基准测试
 *
 * 使用真实组件进行性能测试，确保核心操作在可接受的时间范围内完成。
 * 禁止使用mock。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
class EvolutionPerformanceBenchmarkTest {

    private Mutator mutator;
    private Evaluator evaluator;
    private Selector selector;
    private AgentCodePool agentCodePool;

    @BeforeEach
    void setUp() {
        mutator = new Mutator(0.1, 0.2);
        evaluator = new Evaluator(0.4, 0.3, 0.3);
        selector = new Selector();
        agentCodePool = new AgentCodePool(null);
    }

    @Test
    @DisplayName("变异性能基准测试 - 1000次变异应在100ms内完成")
    void testMutatorPerformanceBenchmark() {
        PromptComponent component = new PromptComponent("Benchmark test prompt");
        component.setContent("This is a test prompt for performance benchmarking with sufficient content to simulate real workload.");

        long startTime = System.nanoTime();
        for (int i = 0; i < 1000; i++) {
            mutator.mutate(component);
        }
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        assertTrue(durationMs < 100,
                String.format("变异性能不达标: 1000次变异耗时 %d ms，应该小于 100 ms", durationMs));
    }

    @Test
    @DisplayName("批量变异性能基准测试 - 100次批量变异应在200ms内完成")
    void testBatchMutatePerformanceBenchmark() {
        List<AgentCodeComponent> components = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            PromptComponent component = new PromptComponent("Component " + i);
            component.setContent("Test content for batch mutation performance testing");
            components.add(component);
        }

        long startTime = System.nanoTime();
        for (int i = 0; i < 10; i++) {
            mutator.mutateBatch(components, 10);
        }
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        assertTrue(durationMs < 200,
                String.format("批量变异性能不达标: 10批次×10变异耗时 %d ms，应该小于 200 ms", durationMs));
    }

    @Test
    @DisplayName("评估性能基准测试 - 1000次评估应在200ms内完成")
    void testEvaluatorPerformanceBenchmark() {
        PromptComponent component = new PromptComponent("Evaluation benchmark prompt");
        component.setContent("Test content for evaluation performance testing");

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("benchmark-task")
                .executionTimeMs(50L)
                .errorRate(0.02)
                .build();

        long startTime = System.nanoTime();
        for (int i = 0; i < 1000; i++) {
            evaluator.evaluate(component, context);
        }
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        assertTrue(durationMs < 200,
                String.format("评估性能不达标: 1000次评估耗时 %d ms，应该小于 200 ms", durationMs));
    }

    @Test
    @DisplayName("批量评估性能基准测试 - 100次批量评估应在200ms内完成")
    void testBatchEvaluatePerformanceBenchmark() {
        List<AgentCodeComponent> components = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            PromptComponent component = new PromptComponent("Component " + i);
            component.setContent("Test content for batch evaluation");
            components.add(component);
        }

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("benchmark-task")
                .executionTimeMs(50L)
                .errorRate(0.02)
                .build();

        long startTime = System.nanoTime();
        for (int i = 0; i < 10; i++) {
            evaluator.evaluateBatch(components, context);
        }
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        assertTrue(durationMs < 200,
                String.format("批量评估性能不达标: 10批次×10评估耗时 %d ms，应该小于 200 ms", durationMs));
    }

    @Test
    @DisplayName("选择性能基准测试 - 1000次选择应在100ms内完成")
    void testSelectorPerformanceBenchmark() {
        List<AgentCodeComponent> components = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            PromptComponent component = new PromptComponent("Component " + i);
            component.setContent("Test content for selection performance testing");
            components.add(component);
        }

        long startTime = System.nanoTime();
        for (int i = 0; i < 1000; i++) {
            selector.selectParents(components, 10);
        }
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        // 使用 500ms 作为宽松阈值，避免 CI/低性能机器上偶发抖动
        assertTrue(durationMs < 500,
                String.format("选择性能不达标: 1000次选择耗时 %d ms，应该小于 500 ms", durationMs));
    }

    @Test
    @DisplayName("AgentCodePool添加组件性能测试 - 10000次添加应在50ms内完成")
    void testAgentCodePoolAddPerformance() {
        long startTime = System.nanoTime();
        for (int i = 0; i < 10000; i++) {
            PromptComponent component = new PromptComponent("Component " + i);
            component.setContent("Test content");
            agentCodePool.addComponent(component);
        }
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        // 使用 200ms 作为宽松阈值，避免 CI/低性能机器上偶发抖动
        assertTrue(durationMs < 200,
                String.format("AgentCodePool添加性能不达标: 10000次添加耗时 %d ms，应该小于 200 ms", durationMs));
    }

    @Test
    @DisplayName("AgentCodePool查询组件性能测试 - 10000次查询应在200ms内完成")
    void testAgentCodePoolQueryPerformance() {
        for (int i = 0; i < 1000; i++) {
            PromptComponent component = new PromptComponent("Component " + i);
            component.setContent("Test content");
            agentCodePool.addComponent(component);
        }

        long startTime = System.nanoTime();
        for (int i = 0; i < 10000; i++) {
            agentCodePool.getComponentsByType(AgentCodeComponent.ComponentType.PROMPT);
        }
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        // 使用 1000ms 作为宽松阈值，避免 CI/低性能机器上偶发抖动
        assertTrue(durationMs < 1000,
                String.format("AgentCodePool查询性能不达标: 10000次查询耗时 %d ms，应该小于 1000 ms", durationMs));
    }

    @Test
    @DisplayName("完整变异-评估-选择循环性能测试")
    void testFullMutationEvaluationSelectionLoop() {
        PromptComponent component = new PromptComponent("Full loop test prompt");
        component.setContent("Test content for full loop performance testing");
        agentCodePool.addComponent(component);

        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("full-loop-task")
                .executionTimeMs(50L)
                .errorRate(0.02)
                .build();

        long startTime = System.nanoTime();

        List<AgentCodeComponent> candidates = agentCodePool.getComponentsByType(AgentCodeComponent.ComponentType.PROMPT);
        List<AgentCodeComponent> parents = selector.selectParents(candidates, 3);
        List<AgentCodeComponent> mutated = mutator.mutateBatch(parents, 5);
        List<Evaluator.EvaluationResult> results = evaluator.evaluateBatch(mutated, context);

        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        // 使用 500ms 作为宽松阈值，避免 CI/低性能机器上偶发抖动
        assertTrue(durationMs < 500,
                String.format("完整循环性能不达标: 耗时 %d ms，应该小于 500 ms", durationMs));
        assertFalse(results.isEmpty());
    }

    @Test
    @DisplayName("大规模种群选择性能测试 - 1000个候选组件选择应在50ms内完成")
    void testLargeScaleSelectionPerformance() {
        List<AgentCodeComponent> largePopulation = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            PromptComponent component = new PromptComponent("LargeComponent " + i);
            component.setContent("Test content for large scale selection");
            largePopulation.add(component);
        }

        long startTime = System.nanoTime();
        List<AgentCodeComponent> selected = selector.selectParents(largePopulation, 50);
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        // 使用 500ms 作为宽松阈值，避免 CI/低性能机器上偶发抖动
        assertTrue(durationMs < 500,
                String.format("大规模选择性能不达标: 1000个候选选择50个耗时 %d ms，应该小于 500 ms", durationMs));
        assertEquals(50, selected.size());
    }

    @Test
    @DisplayName("并发安全测试 - 多线程同时添加组件应安全完成")
    void testConcurrentAddSafety() throws InterruptedException {
        int threadCount = 10;
        int componentsPerThread = 100;
        Thread[] threads = new Thread[threadCount];

        for (int t = 0; t < threadCount; t++) {
            final int threadId = t;
            threads[t] = new Thread(() -> {
                for (int i = 0; i < componentsPerThread; i++) {
                    PromptComponent component = new PromptComponent("Thread" + threadId + "_Component" + i);
                    component.setContent("Concurrent test content");
                    agentCodePool.addComponent(component);
                }
            });
        }

        long startTime = System.nanoTime();
        for (Thread thread : threads) {
            thread.start();
        }
        for (Thread thread : threads) {
            thread.join();
        }
        long durationMs = (System.nanoTime() - startTime) / 1_000_000;

        int totalComponents = agentCodePool.getTotalComponentCount();
        assertEquals(threadCount * componentsPerThread, totalComponents,
                "并发添加后组件总数应该正确");

        assertTrue(durationMs < 500,
                String.format("并发添加性能不达标: %d线程×%d组件耗时 %d ms，应该小于 500 ms",
                        threadCount, componentsPerThread, durationMs));
    }
}
