package com.weiransoft.woagent.core.evolution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AgentPopulation单元测试
 *
 * 测试种群管理功能。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
class AgentPopulationTest {

    private AgentPopulation population;

    @Mock
    private AgentVersionRepository mockRepository;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        population = new AgentPopulation(mockRepository);
    }

    @Test
    @DisplayName("测试添加Agent到种群")
    void testAddToPopulation() {
        AgentPopulation.AgentPopulationEntry entry = createEntry("agent-1", 1, 80.0);

        boolean result = population.addToPopulation(entry);

        assertTrue(result);
        assertEquals(1, population.getPopulationSize("agent-1"));
    }

    @Test
    @DisplayName("测试批量添加Agent到种群")
    void testAddBatchToPopulation() {
        AgentPopulation.AgentPopulationEntry entry1 = createEntry("agent-1", 1, 80.0);
        AgentPopulation.AgentPopulationEntry entry2 = createEntry("agent-1", 1, 85.0);

        int count = population.addBatchToPopulation(List.of(entry1, entry2));

        assertEquals(2, count);
    }

    @Test
    @DisplayName("测试添加null条目应失败")
    void testAddNullEntry() {
        boolean result = population.addToPopulation(null);
        assertFalse(result);
    }

    @Test
    @DisplayName("测试获取种群")
    void testGetPopulation() {
        AgentPopulation.AgentPopulationEntry entry = createEntry("agent-1", 1, 80.0);
        population.addToPopulation(entry);

        List<AgentPopulation.AgentPopulationEntry> entries = population.getPopulation("agent-1");

        assertFalse(entries.isEmpty());
        assertEquals(1, entries.size());
    }

    @Test
    @DisplayName("测试获取指定代数Agent")
    void testGetByGeneration() {
        AgentPopulation.AgentPopulationEntry entry1 = createEntry("agent-1", 1, 80.0);
        AgentPopulation.AgentPopulationEntry entry2 = createEntry("agent-1", 2, 85.0);
        population.addToPopulation(entry1);
        population.addToPopulation(entry2);

        List<AgentPopulation.AgentPopulationEntry> generation1 = population.getByGeneration("agent-1", 1);

        assertEquals(1, generation1.size());
        assertEquals(1, generation1.get(0).getGeneration());
    }

    @Test
    @DisplayName("测试选择Top Performers")
    void testSelectTopPerformers() {
        population.addToPopulation(createEntry("agent-1", 1, 70.0));
        population.addToPopulation(createEntry("agent-1", 1, 90.0));
        population.addToPopulation(createEntry("agent-1", 1, 80.0));

        List<AgentPopulation.AgentPopulationEntry> top = population.selectTopPerformers("agent-1", 2);

        assertEquals(2, top.size());
    }

    @Test
    @DisplayName("测试选择父辈")
    void testSelectParents() {
        AgentPopulation.AgentPopulationEntry entry1 = createEntry("agent-1", 1, 70.0);
        AgentPopulation.AgentPopulationEntry entry2 = createEntry("agent-1", 2, 85.0);
        population.addToPopulation(entry1);
        population.addToPopulation(entry2);

        List<AgentPopulation.AgentPopulationEntry> parents = population.selectParents("agent-1", 1);

        assertFalse(parents.isEmpty());
    }

    @Test
    @DisplayName("测试获取当前代数")
    void testGetCurrentGeneration() {
        AgentPopulation.AgentPopulationEntry entry = createEntry("agent-1", 3, 80.0);
        population.addToPopulation(entry);

        int generation = population.getCurrentGeneration("agent-1");

        assertEquals(3, generation);
    }

    @Test
    @DisplayName("测试获取下一代数")
    void testGetNextGeneration() {
        AgentPopulation.AgentPopulationEntry entry = createEntry("agent-1", 2, 80.0);
        population.addToPopulation(entry);

        int nextGen = population.getNextGeneration("agent-1");

        assertEquals(3, nextGen);
    }

    @Test
    @DisplayName("测试进化历史记录")
    void testEvolutionHistory() {
        AgentPopulation.AgentPopulationEntry entry = createEntry("agent-1", 1, 80.0);
        population.addToPopulation(entry);

        AgentPopulation.EvolutionEvent event = AgentPopulation.EvolutionEvent.mutation(
                "agent-1", 1, "component-1", "random");
        population.recordEvolutionEvent("agent-1", event);

        AgentPopulation.EvolutionHistory history = population.getEvolutionHistory("agent-1");

        assertNotNull(history);
        assertFalse(history.getEvents().isEmpty());
    }

    @Test
    @DisplayName("测试种群统计信息")
    void testGetStatistics() {
        population.addToPopulation(createEntry("agent-1", 1, 70.0));
        population.addToPopulation(createEntry("agent-1", 1, 90.0));
        population.addToPopulation(createEntry("agent-1", 1, 80.0));

        AgentPopulation.PopulationStatistics stats = population.getStatistics("agent-1");

        assertEquals(3, stats.getPopulationSize());
        assertEquals(90.0, stats.getBestPerformance(), 0.01);
        assertEquals(70.0, stats.getWorstPerformance(), 0.01);
        assertTrue(stats.getAveragePerformance() > 0);
    }

    @Test
    @DisplayName("测试清空种群")
    void testClearPopulation() {
        AgentPopulation.AgentPopulationEntry entry = createEntry("agent-1", 1, 80.0);
        population.addToPopulation(entry);

        population.clearPopulation("agent-1");

        assertEquals(0, population.getPopulationSize("agent-1"));
    }

    @Test
    @DisplayName("测试TopN设置")
    void testSetTopN() {
        population.setTopN(20);
        assertEquals(20, population.getTopN());
    }

    @Test
    @DisplayName("测试AgentPopulationEntry创建")
    void testAgentPopulationEntryCreate() {
        AgentPopulation.AgentPopulationEntry entry = AgentPopulation.AgentPopulationEntry.create(
                "agent-1",
                1,
                AgentCodeComponent.ComponentType.PROMPT,
                "Test content",
                85.0
        );

        assertNotNull(entry.getEntryId());
        assertEquals("agent-1", entry.getAgentId());
        assertEquals(1, entry.getGeneration());
        assertEquals(85.0, entry.getPerformanceScore());
    }

    @Test
    @DisplayName("测试EvolutionEvent创建")
    void testEvolutionEventCreate() {
        AgentPopulation.EvolutionEvent mutation = AgentPopulation.EvolutionEvent.mutation(
                "agent-1", 1, "component-1", "crossover");

        assertEquals("MUTATION", mutation.getEventType());
        assertEquals(1, mutation.getGeneration());

        AgentPopulation.EvolutionEvent selection = AgentPopulation.EvolutionEvent.selection(
                "agent-1", 2, "component-2");

        assertEquals("SELECTION", selection.getEventType());

        AgentPopulation.EvolutionEvent evaluation = AgentPopulation.EvolutionEvent.evaluation(
                "agent-1", 3, "component-3", 90.0);

        assertEquals("EVALUATION", evaluation.getEventType());
        assertEquals(90.0, evaluation.getScoreAfter());
    }

    @Test
    @DisplayName("测试进化历史按类型查询")
    void testGetEventsByType() {
        AgentPopulation.AgentPopulationEntry entry = createEntry("agent-1", 1, 80.0);
        population.addToPopulation(entry);

        AgentPopulation.EvolutionEvent mutation = AgentPopulation.EvolutionEvent.mutation(
                "agent-1", 1, "component-1", "random");
        AgentPopulation.EvolutionEvent selection = AgentPopulation.EvolutionEvent.selection(
                "agent-1", 1, "component-2");

        population.recordEvolutionEvent("agent-1", mutation);
        population.recordEvolutionEvent("agent-1", selection);

        AgentPopulation.EvolutionHistory history = population.getEvolutionHistory("agent-1");
        List<AgentPopulation.EvolutionEvent> mutations = history.getEventsByType("MUTATION");

        assertEquals(1, mutations.size());
    }

    private AgentPopulation.AgentPopulationEntry createEntry(String agentId, int generation, double score) {
        AgentPopulation.AgentPopulationEntry entry = new AgentPopulation.AgentPopulationEntry();
        entry.setAgentId(agentId);
        entry.setGeneration(generation);
        entry.setPerformanceScore(score);
        entry.setComponentType(AgentCodeComponent.ComponentType.PROMPT);
        entry.setComponentContent("Test content");
        return entry;
    }
}
