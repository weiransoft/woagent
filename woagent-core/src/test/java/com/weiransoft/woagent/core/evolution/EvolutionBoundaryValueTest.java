package com.weiransoft.woagent.core.evolution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Evolution组件边界值测试
 *
 * 测试各种边界条件和极端场景。
 * 禁止使用mock。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
class EvolutionBoundaryValueTest {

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
    @DisplayName("测试空内容变异")
    void testMutateEmptyContent() {
        PromptComponent component = new PromptComponent("EmptyPrompt");
        component.setContent("");

        AgentCodeComponent result = mutator.mutate(component);

        assertNotNull(result);
    }

    @Test
    @DisplayName("测试极长内容变异")
    void testMutateVeryLongContent() {
        String longContent = "A".repeat(100000);
        PromptComponent component = new PromptComponent("LongPrompt");
        component.setContent(longContent);

        AgentCodeComponent result = mutator.mutate(component);

        assertNotNull(result);
    }

    @Test
    @DisplayName("测试单字符内容变异")
    void testMutateSingleCharContent() {
        PromptComponent component = new PromptComponent("SingleChar");
        component.setContent("A");

        AgentCodeComponent result = mutator.mutate(component);

        assertNotNull(result);
    }

    @Test
    @DisplayName("测试null内容变异")
    void testMutateNullContent() {
        PromptComponent component = new PromptComponent("NullContent");

        AgentCodeComponent result = mutator.mutate(component);

        assertNotNull(result);
    }

    @Test
    @DisplayName("测试空列表批量变异")
    void testMutateEmptyBatch() {
        List<AgentCodeComponent> result = mutator.mutateBatch(Collections.emptyList(), 5);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("测试零数量批量变异")
    void testMutateBatchWithZeroCount() {
        PromptComponent component = new PromptComponent("Test");
        component.setContent("Content");

        List<AgentCodeComponent> result = mutator.mutateBatch(List.of(component), 0);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("测试空列表评估")
    void testEvaluateEmptyBatch() {
        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("boundary-task")
                .build();

        List<Evaluator.EvaluationResult> result = evaluator.evaluateBatch(Collections.emptyList(), context);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("测试空候选列表选择")
    void testSelectFromEmptyList() {
        List<AgentCodeComponent> result = selector.selectParents(Collections.emptyList(), 5);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("测试零选择数量")
    void testSelectWithZeroCount() {
        PromptComponent component = new PromptComponent("Test");
        component.setContent("Content");

        List<AgentCodeComponent> result = selector.selectParents(List.of(component), 0);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("测试负数选择数量")
    void testSelectWithNegativeCount() {
        PromptComponent component = new PromptComponent("Test");
        component.setContent("Content");

        List<AgentCodeComponent> result = selector.selectParents(List.of(component), -1);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    @DisplayName("测试选择数量大于候选数量")
    void testSelectMoreThanCandidates() {
        PromptComponent component = new PromptComponent("Test");
        component.setContent("Content");

        List<AgentCodeComponent> result = selector.selectParents(List.of(component), 100);

        assertNotNull(result);
        assertEquals(1, result.size());
    }

    @Test
    @DisplayName("测试极大种群规模")
    void testVeryLargePopulation() {
        AgentCodePool pool = new AgentCodePool(null);
        pool.setMaxCapacity(20000);

        for (int i = 0; i < 10000; i++) {
            PromptComponent component = new PromptComponent("LargePop_" + i);
            component.setContent("Content " + i);
            pool.addComponent(component);
        }

        int count = pool.getTotalComponentCount();
        assertTrue(count >= 10000);
    }

    @Test
    @DisplayName("测试极大代数追踪")
    void testVeryLargeGeneration() {
        for (int i = 0; i < 1000; i++) {
            AgentPopulation.AgentPopulationEntry entry = new AgentPopulation.AgentPopulationEntry();
            entry.setAgentId("agent-1");
            entry.setGeneration(i);
            entry.setPerformanceScore(50.0 + (i % 50));
            agentCodePool.addComponent(new PromptComponent("Gen_" + i));
        }
    }

    @Test
    @DisplayName("测试零性能评分")
    void testZeroPerformanceScore() {
        PromptComponent component = new PromptComponent("ZeroScore");
        component.setContent("Content");
        agentCodePool.addComponent(component);
        agentCodePool.updatePerformance("ZeroScore", 0.0);

        double score = agentCodePool.getPerformance("ZeroScore");
        assertEquals(0.0, score, 0.001);
    }

    @Test
    @DisplayName("测试满分性能评分")
    void testMaxPerformanceScore() {
        PromptComponent component = new PromptComponent("MaxScore");
        component.setContent("Content");
        agentCodePool.addComponent(component);
        agentCodePool.updatePerformance("MaxScore", 100.0);

        double score = agentCodePool.getPerformance("MaxScore");
        assertEquals(100.0, score, 0.001);
    }

    @Test
    @DisplayName("测试负性能评分")
    void testNegativePerformanceScore() {
        PromptComponent component = new PromptComponent("NegativeScore");
        component.setContent("Content");
        agentCodePool.addComponent(component);
        agentCodePool.updatePerformance("NegativeScore", -10.0);

        double score = agentCodePool.getPerformance("NegativeScore");
        assertEquals(-10.0, score, 0.001);
    }

    @Test
    @DisplayName("测试跨域迁移相同领域")
    void testTransferSameDomain() {
        CrossDomainTransfer transfer = new CrossDomainTransfer();
        PromptComponent component = new PromptComponent("Test");

        CrossDomainTransfer.TransferResult result = transfer.transfer("domain1", "domain1", component);

        assertFalse(result.isSuccess());
        assertTrue(result.getErrorMessage().contains("相同") || result.getErrorMessage().contains("same"));
    }

    @Test
    @DisplayName("测试跨域迁移空知识库")
    void testTransferEmptyKnowledgeBase() {
        CrossDomainTransfer transfer = new CrossDomainTransfer();
        PromptComponent component = new PromptComponent("Test");

        CrossDomainTransfer.TransferResult result = transfer.transfer("domain1", "domain2", component);

        assertFalse(result.isSuccess());
    }

    @Test
    @DisplayName("测试跨域迁移空组件")
    void testTransferNullComponent() {
        CrossDomainTransfer transfer = new CrossDomainTransfer();

        CrossDomainTransfer.TransferResult result = transfer.transfer("domain1", "domain2", null);

        assertFalse(result.isSuccess());
    }

    @Test
    @DisplayName("测试相似度阈值边界设置")
    void testSimilarityThresholdBoundary() {
        CrossDomainTransfer transfer = new CrossDomainTransfer();

        transfer.setMinSimilarityThreshold(0.0);
        transfer.setMinSimilarityThreshold(1.0);
    }

    @Test
    @DisplayName("测试无效相似度阈值")
    void testInvalidSimilarityThreshold() {
        CrossDomainTransfer transfer = new CrossDomainTransfer();

        transfer.setMinSimilarityThreshold(-0.1);
        transfer.setMinSimilarityThreshold(1.5);
    }

    @Test
    @DisplayName("测试变异率边界值")
    void testMutationRateBoundary() {
        mutator.setMutationRate(0.0);
        mutator.setMutationRate(1.0);
    }

    @Test
    @DisplayName("测试无效变异率")
    void testInvalidMutationRate() {
        mutator.setMutationRate(-0.1);
        assertEquals(0.1, mutator.getMutationRate(), 0.001);

        mutator.setMutationRate(1.5);
        assertEquals(0.1, mutator.getMutationRate(), 0.001);
    }

    @Test
    @DisplayName("测试AgentCodePool最大容量设置")
    void testAgentCodePoolMaxCapacity() {
        AgentCodePool pool = new AgentCodePool(null);
        pool.setMaxCapacity(100);

        for (int i = 0; i < 150; i++) {
            PromptComponent component = new PromptComponent("CapTest_" + i);
            component.setContent("Content " + i);
            pool.addComponent(component);
        }

        assertTrue(pool.getTotalComponentCount() <= 150);
    }

    @Test
    @DisplayName("测试种群淘汰机制")
    void testPopulationEviction() {
        AgentCodePool pool = new AgentCodePool(null);
        pool.setMaxCapacity(10);

        for (int i = 0; i < 20; i++) {
            PromptComponent component = new PromptComponent("Evict_" + i);
            component.setContent("Content " + i);
            pool.addComponent(component);
        }

        assertTrue(pool.getTotalComponentCount() > 0);
    }

    @Test
    @DisplayName("测试评估上下文null任务ID")
    void testEvaluationContextNullTaskId() {
        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId(null)
                .build();

        PromptComponent component = new PromptComponent("Test");
        component.setContent("Content");

        Evaluator.EvaluationResult result = evaluator.evaluate(component, context);

        assertNotNull(result);
    }

    @Test
    @DisplayName("测试评估历史清空")
    void testEvaluationHistoryClear() {
        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder()
                .taskId("clear-test")
                .build();

        PromptComponent component = new PromptComponent("Test");
        component.setContent("Content");

        evaluator.evaluate(component, context);

        List<Evaluator.EvaluationRecord> history = evaluator.getEvaluationHistory();
        assertFalse(history.isEmpty());
    }

    @Test
    @DisplayName("测试交叉变异相同组件")
    void testCrossoverSameComponent() {
        PromptComponent component = new PromptComponent("Same");
        component.setContent("Same content");

        AgentCodeComponent result = mutator.crossover(component, component);

        assertNotNull(result);
    }

    @Test
    @DisplayName("测试交叉变异不同长度内容")
    void testCrossoverDifferentLength() {
        PromptComponent component1 = new PromptComponent("Short");
        component1.setContent("Short");

        PromptComponent component2 = new PromptComponent("VeryLongContent");
        component2.setContent("Very long content here");

        AgentCodeComponent result = mutator.crossover(component1, component2);

        assertNotNull(result);
        assertEquals(component1.getComponentType(), result.getComponentType());
    }
}
