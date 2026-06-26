package com.weiransoft.woagent.core.evolution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Selector单元测试
 *
 * 测试选择器的各种选择策略。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
class SelectorTest {

    private Selector selector;

    @BeforeEach
    void setUp() {
        selector = new Selector();
    }

    @Test
    @DisplayName("测试默认策略设置")
    void testSetDefaultStrategy() {
        selector.setDefaultStrategy(Selector.SelectionStrategy.TOURNAMENT);
        assertEquals(Selector.SelectionStrategy.TOURNAMENT, selector.getDefaultStrategy());
    }

    @Test
    @DisplayName("测试TopK设置")
    void testSetDefaultTopK() {
        selector.setDefaultTopK(20);
    }

    @Test
    @DisplayName("测试锦标赛数量设置")
    void testSetDefaultTournamentSize() {
        selector.setDefaultTournamentSize(10);
    }

    @Test
    @DisplayName("测试空列表选择应返回空列表")
    void testSelectParentsEmptyList() {
        List<AgentCodeComponent> selected = selector.selectParents(List.of(), 5);
        assertTrue(selected.isEmpty());
    }

    @Test
    @DisplayName("测试null列表选择应返回空列表")
    void testSelectParentsNullList() {
        List<AgentCodeComponent> selected = selector.selectParents(null, 5);
        assertTrue(selected.isEmpty());
    }

    @Test
    @DisplayName("测试零选择数量应返回空列表")
    void testSelectParentsZeroCount() {
        PromptComponent component = new PromptComponent("Test prompt");
        List<AgentCodeComponent> selected = selector.selectParents(List.of(component), 0);
        assertTrue(selected.isEmpty());
    }

    @Test
    @DisplayName("测试负数选择数量应返回空列表")
    void testSelectParentsNegativeCount() {
        PromptComponent component = new PromptComponent("Test prompt");
        List<AgentCodeComponent> selected = selector.selectParents(List.of(component), -1);
        assertTrue(selected.isEmpty());
    }

    @Test
    @DisplayName("测试TopK策略选择")
    void testTopKStrategy() {
        selector.setDefaultStrategy(Selector.SelectionStrategy.TOP_K);

        PromptComponent component1 = new PromptComponent("Prompt 1");
        PromptComponent component2 = new PromptComponent("Prompt 2");
        PromptComponent component3 = new PromptComponent("Prompt 3");
        List<AgentCodeComponent> candidates = List.of(component1, component2, component3);

        List<AgentCodeComponent> selected = selector.selectParents(candidates, 2);

        assertEquals(2, selected.size());
    }

    @Test
    @DisplayName("测试随机策略选择")
    void testRandomStrategy() {
        selector.setDefaultStrategy(Selector.SelectionStrategy.RANDOM);

        PromptComponent component1 = new PromptComponent("Prompt 1");
        PromptComponent component2 = new PromptComponent("Prompt 2");
        List<AgentCodeComponent> candidates = List.of(component1, component2);

        List<AgentCodeComponent> selected = selector.selectParents(candidates, 2);

        assertEquals(2, selected.size());
    }

    @Test
    @DisplayName("测试锦标赛策略选择")
    void testTournamentStrategy() {
        selector.setDefaultStrategy(Selector.SelectionStrategy.TOURNAMENT);

        PromptComponent component1 = new PromptComponent("Prompt 1");
        PromptComponent component2 = new PromptComponent("Prompt 2");
        PromptComponent component3 = new PromptComponent("Prompt 3");
        List<AgentCodeComponent> candidates = List.of(component1, component2, component3);

        List<AgentCodeComponent> selected = selector.selectParents(candidates, 2);

        assertEquals(2, selected.size());
    }

    @Test
    @DisplayName("测试混合策略选择")
    void testHybridStrategy() {
        selector.setDefaultStrategy(Selector.SelectionStrategy.HYBRID);

        PromptComponent component1 = new PromptComponent("Prompt 1");
        PromptComponent component2 = new PromptComponent("Prompt 2");
        PromptComponent component3 = new PromptComponent("Prompt 3");
        PromptComponent component4 = new PromptComponent("Prompt 4");
        PromptComponent component5 = new PromptComponent("Prompt 5");
        List<AgentCodeComponent> candidates = List.of(component1, component2, component3, component4, component5);

        List<AgentCodeComponent> selected = selector.selectParents(candidates, 3);

        assertEquals(3, selected.size());
    }

    @Test
    @DisplayName("测试指定策略选择")
    void testSelectParentsWithStrategy() {
        PromptComponent component1 = new PromptComponent("Prompt 1");
        PromptComponent component2 = new PromptComponent("Prompt 2");
        List<AgentCodeComponent> candidates = List.of(component1, component2);

        List<AgentCodeComponent> selected = selector.selectParents(
                candidates, 2, Selector.SelectionStrategy.TOP_K);

        assertEquals(2, selected.size());
    }

    @Test
    @DisplayName("测试选择数量大于候选数量")
    void testSelectParentsMoreThanCandidates() {
        PromptComponent component1 = new PromptComponent("Prompt 1");
        List<AgentCodeComponent> candidates = List.of(component1);

        List<AgentCodeComponent> selected = selector.selectParents(candidates, 5);

        assertEquals(1, selected.size());
    }

    @Test
    @DisplayName("测试选择最佳组件")
    void testSelectBest() {
        PromptComponent component1 = new PromptComponent("Prompt 1");
        PromptComponent component2 = new PromptComponent("Prompt 2");
        List<AgentCodeComponent> candidates = List.of(component1, component2);

        Optional<AgentCodeComponent> best = selector.selectBest(candidates);

        assertTrue(best.isPresent());
    }

    @Test
    @DisplayName("测试空列表选择最佳组件应返回空Optional")
    void testSelectBestEmptyList() {
        Optional<AgentCodeComponent> best = selector.selectBest(List.of());
        assertTrue(best.isEmpty());
    }

    @Test
    @DisplayName("测试SelectionResult封装")
    void testSelectionResult() {
        PromptComponent component1 = new PromptComponent("Prompt 1");
        PromptComponent component2 = new PromptComponent("Prompt 2");
        List<AgentCodeComponent> selected = List.of(component1, component2);

        Selector.SelectionResult result = new Selector.SelectionResult(
                selected,
                Selector.SelectionStrategy.TOP_K,
                10,
                100L
        );

        assertEquals(2, result.getSelectedParents().size());
        assertEquals(Selector.SelectionStrategy.TOP_K, result.getStrategy());
        assertEquals(10, result.getTotalCandidates());
        assertEquals(100L, result.getSelectionTimeMs());
        assertEquals(2, result.getSelectionCount());
        assertNotNull(result.toSummary());
    }

    @Test
    @DisplayName("测试SelectionStrategy枚举")
    void testSelectionStrategyEnum() {
        assertEquals("Top-K选择", Selector.SelectionStrategy.TOP_K.getDisplayName());
        assertEquals("锦标赛选择", Selector.SelectionStrategy.TOURNAMENT.getDisplayName());
        assertEquals("随机选择", Selector.SelectionStrategy.RANDOM.getDisplayName());
        assertEquals("混合选择", Selector.SelectionStrategy.HYBRID.getDisplayName());

        assertEquals("选择性能最优的K个组件", Selector.SelectionStrategy.TOP_K.getDescription());
        assertEquals("从随机样本中选择最优组件", Selector.SelectionStrategy.TOURNAMENT.getDescription());
    }
}
