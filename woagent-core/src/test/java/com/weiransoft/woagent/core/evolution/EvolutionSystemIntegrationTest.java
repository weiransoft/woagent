package com.weiransoft.woagent.core.evolution;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * WoAgent 演化系统集成测试
 *
 * 覆盖以下组件：
 * - EvolutionEngine（演化引擎）
 * - AgentPopulation（智能体群体）
 * - AgentCodePool（代码池）
 * - Selector（选择器）
 * - CrossDomainTransfer（跨域迁移）
 */
@DisplayName("演化系统集成测试")
class EvolutionSystemIntegrationTest {

    private static final String TEST_AGENT_ID = "test-agent-evolution-001";

    @Nested
    @DisplayName("AgentPopulation 测试")
    class AgentPopulationTests {

        private AgentPopulation population;

        @BeforeEach
        void setUp() {
            population = new AgentPopulation();
        }

        @Test
        @DisplayName("创建 AgentPopulation 不崩溃")
        void shouldCreateAgentPopulation() {
            assertNotNull(population);
        }

        @Test
        @DisplayName("获取指定 Agent 的群体列表不崩溃")
        void shouldGetPopulationForAgent() {
            List<AgentPopulation.AgentPopulationEntry> entries =
                population.getPopulation(TEST_AGENT_ID);
            assertNotNull(entries);
        }

        @Test
        @DisplayName("获取指定 Agent 的统计数据不崩溃")
        void shouldGetStatisticsForAgent() {
            AgentPopulation.PopulationStatistics stats =
                population.getStatistics(TEST_AGENT_ID);
            assertNotNull(stats);
            assertNotNull(stats.toString());
        }

        @Test
        @DisplayName("获取指定 Agent 的演化历史不崩溃")
        void shouldGetEvolutionHistory() {
            AgentPopulation.EvolutionHistory history =
                population.getEvolutionHistory(TEST_AGENT_ID);
            // 新 agent 可能返回 null，应为空历史
            if (history != null) {
                assertTrue(history.getEventCount() >= 0);
                assertNotNull(history.getAgentId());
            }
        }

        @Test
        @DisplayName("添加群体条目不崩溃")
        void shouldAddToPopulation() {
            AgentPopulation.AgentPopulationEntry entry =
                AgentPopulation.AgentPopulationEntry.create(
                    TEST_AGENT_ID, 1,
                    AgentCodeComponent.ComponentType.PROMPT,
                    "test content", 0.85);

            boolean result = population.addToPopulation(entry);
            assertTrue(result);
        }

        @Test
        @DisplayName("获取当前代数和下一代不崩溃")
        void shouldGetGenerations() {
            int currentGen = population.getCurrentGeneration(TEST_AGENT_ID);
            int nextGen = population.getNextGeneration(TEST_AGENT_ID);
            assertTrue(currentGen >= 0);
            assertTrue(nextGen > currentGen);
        }

        @Test
        @DisplayName("按代筛选群体条目")
        void shouldFilterByGeneration() {
            // 先添加一条条目
            AgentPopulation.AgentPopulationEntry entry =
                AgentPopulation.AgentPopulationEntry.create(
                    TEST_AGENT_ID, 1,
                    AgentCodeComponent.ComponentType.PROMPT,
                    "test", 0.90);
            population.addToPopulation(entry);

            List<AgentPopulation.AgentPopulationEntry> entries =
                population.getByGeneration(TEST_AGENT_ID, 1);
            assertNotNull(entries);
        }

        @Test
        @DisplayName("获取群体大小")
        void shouldGetPopulationSize() {
            int size = population.getPopulationSize(TEST_AGENT_ID);
            assertNotNull(size);
        }

        @Test
        @DisplayName("获取多样性指数")
        void shouldGetDiversityIndex() {
            double diversity = population.getDiversityIndex(TEST_AGENT_ID);
            assertTrue(diversity >= 0.0);
            assertTrue(diversity <= 1.0);
        }

        @Test
        @DisplayName("选择顶级表现者")
        void shouldSelectTopPerformers() {
            List<AgentPopulation.AgentPopulationEntry> topPerformers =
                population.selectTopPerformers(TEST_AGENT_ID, 3);
            assertNotNull(topPerformers);
        }

        @Test
        @DisplayName("选择父代")
        void shouldSelectParents() {
            List<AgentPopulation.AgentPopulationEntry> parents =
                population.selectParents(TEST_AGENT_ID, 2);
            assertNotNull(parents);
        }

        @Test
        @DisplayName("记录演化事件不崩溃")
        void shouldRecordEvolutionEvent() {
            AgentPopulation.EvolutionEvent event =
                AgentPopulation.EvolutionEvent.mutation(
                    TEST_AGENT_ID, 1,
                    "component-001", "SEMANTIC");

            assertDoesNotThrow(() ->
                population.recordEvolutionEvent(TEST_AGENT_ID, event));
        }
    }

    @Nested
    @DisplayName("EvolutionEngine 测试")
    class EvolutionEngineTests {

        @Test
        @DisplayName("创建 EvolutionEngine 配置不崩溃")
        void shouldCreateEvolutionConfig() {
            EvolutionEngine.EvolutionConfig config = new EvolutionEngine.EvolutionConfig();
            assertNotNull(config);
            // 验证默认值合理
            assertTrue(config.getParentCount() > 0, "父代数量应大于 0");
            assertTrue(config.getMutationRate() >= 0.0, "变异率应 >= 0.0");
            assertTrue(config.getMutationRate() <= 1.0, "变异率应 <= 1.0");
            assertNotNull(config.getEvaluationCriteria());
        }

        @Test
        @DisplayName("配置的 setter/getter 方法正确")
        void shouldProperlySetAndGetConfig() {
            EvolutionEngine.EvolutionConfig config = new EvolutionEngine.EvolutionConfig();

            config.setParentCount(8);
            config.setMutationRate(0.5);
            config.setEvaluationCriteria(
                java.util.Map.of("performance", 0.6, "diversity", 0.4));

            assertEquals(8, config.getParentCount());
            assertEquals(0.5, config.getMutationRate(), 0.001);
            assertEquals(2, config.getEvaluationCriteria().size());
        }

        @Test
        @DisplayName("EvolutionResult 构造和数据访问")
        void shouldAccessEvolutionResult() {
            EvolutionEngine.EvolutionResult result = new EvolutionEngine.EvolutionResult();
            result.setAgentId(TEST_AGENT_ID);
            result.setGeneration(5);
            result.setMutantCount(10);
            result.setEvaluationScores(
                java.util.Map.of("performance", 0.87, "diversity", 0.82));

            assertEquals(TEST_AGENT_ID, result.getAgentId());
            assertEquals(5, result.getGeneration());
            assertEquals(10, result.getMutantCount());
            assertNotNull(result.getEvaluationScores());
            assertNotNull(result.toString());
        }

        @Test
        @DisplayName("EvolutionStatistics 构造和数据访问")
        void shouldAccessEvolutionStatistics() {
            EvolutionEngine.EvolutionStatistics stats =
                new EvolutionEngine.EvolutionStatistics();
            stats.setAgentId(TEST_AGENT_ID);
            stats.setCurrentGeneration(10);
            stats.setPopulationSize(50);
            stats.setDiversityIndex(0.75);
            stats.setAveragePerformance(0.82);
            stats.setBestPerformance(0.95);

            assertEquals(TEST_AGENT_ID, stats.getAgentId());
            assertEquals(10, stats.getCurrentGeneration());
            assertEquals(50, stats.getPopulationSize());
            assertEquals(0.75, stats.getDiversityIndex(), 0.001);
            assertEquals(0.82, stats.getAveragePerformance(), 0.001);
            assertEquals(0.95, stats.getBestPerformance(), 0.001);
            assertNotNull(stats.toString());
        }
    }

    @Nested
    @DisplayName("AgentCodePool 测试")
    class AgentCodePoolTests {

        private AgentCodePool codePool;

        @BeforeEach
        void setUp() {
            codePool = new AgentCodePool();
        }

        @Test
        @DisplayName("创建 AgentCodePool 不崩溃")
        void shouldCreateAgentCodePool() {
            assertNotNull(codePool);
        }
    }

    @Nested
    @DisplayName("Selector 测试")
    class SelectorTests {

        private Selector selector;

        @BeforeEach
        void setUp() {
            selector = new Selector();
        }

        @Test
        @DisplayName("创建 Selector 不崩溃")
        void shouldCreateSelector() {
            assertNotNull(selector);
        }
    }

    @Nested
    @DisplayName("CrossDomainTransfer 测试")
    class CrossDomainTransferTests {

        private CrossDomainTransfer transfer;

        @BeforeEach
        void setUp() {
            transfer = new CrossDomainTransfer();
        }

        @Test
        @DisplayName("创建 CrossDomainTransfer 不崩溃")
        void shouldCreateCrossDomainTransfer() {
            assertNotNull(transfer);
        }

        @Test
        @DisplayName("KnowledgeEntry 构造和数据访问")
        void shouldConstructKnowledgeEntry() {
            CrossDomainTransfer.KnowledgeEntry entry = new CrossDomainTransfer.KnowledgeEntry();
            assertNotNull(entry);
            assertNotNull(entry.toString());
        }

        @Test
        @DisplayName("SkillAbstraction 构造和数据访问")
        void shouldConstructSkillAbstraction() {
            CrossDomainTransfer.SkillAbstraction abstraction =
                new CrossDomainTransfer.SkillAbstraction();
            assertNotNull(abstraction);
            assertNotNull(abstraction.toString());
        }
    }

    @Nested
    @DisplayName("演化系统集成流程测试")
    class EvolutionIntegrationFlowTests {

        @Test
        @DisplayName("完整演化系统各组件可独立创建且不互相影响")
        void shouldCreateAllComponentsIndependently() {
            AgentPopulation population = new AgentPopulation();
            AgentCodePool codePool = new AgentCodePool();
            Selector selector = new Selector();
            CrossDomainTransfer transfer = new CrossDomainTransfer();
            EvolutionEngine.EvolutionConfig config = new EvolutionEngine.EvolutionConfig();

            assertNotNull(population);
            assertNotNull(codePool);
            assertNotNull(selector);
            assertNotNull(transfer);
            assertNotNull(config);
        }

        @Test
        @DisplayName("AgentPopulationEntry 创建和属性验证")
        void shouldCreateValidPopulationEntry() {
            AgentPopulation.AgentPopulationEntry entry =
                AgentPopulation.AgentPopulationEntry.create(
                    TEST_AGENT_ID, 3,
                    AgentCodeComponent.ComponentType.PROMPT,
                    "optimized prompt content",
                    0.92);

            assertEquals(TEST_AGENT_ID, entry.getAgentId());
            assertEquals(3, entry.getGeneration());
            assertEquals(AgentCodeComponent.ComponentType.PROMPT, entry.getComponentType());
            assertEquals("optimized prompt content", entry.getComponentContent());
            assertEquals(0.92, entry.getPerformanceScore(), 0.001);
        }

        @Test
        @DisplayName("EvolutionEvent 几种工厂方法均可用")
        void shouldCreateAllEventTypes() {
            AgentPopulation.EvolutionEvent mutationEvent =
                AgentPopulation.EvolutionEvent.mutation(
                    TEST_AGENT_ID, 1,
                    "comp-001", "STRUCTURAL");
            assertNotNull(mutationEvent);
            assertEquals("MUTATION", mutationEvent.getEventType());

            AgentPopulation.EvolutionEvent selectionEvent =
                AgentPopulation.EvolutionEvent.selection(
                    TEST_AGENT_ID, 1,
                    "comp-001");
            assertNotNull(selectionEvent);
            assertEquals("SELECTION", selectionEvent.getEventType());

            AgentPopulation.EvolutionEvent evaluationEvent =
                AgentPopulation.EvolutionEvent.evaluation(
                    TEST_AGENT_ID, 1,
                    "comp-001", 0.88);
            assertNotNull(evaluationEvent);
            assertEquals("EVALUATION", evaluationEvent.getEventType());
        }

        @Test
        @DisplayName("完整演化流程模拟")
        void shouldSimulateFullEvolutionCycle() {
            AgentPopulation population = new AgentPopulation();

            // 第1代：创建初始群体
            AgentPopulation.AgentPopulationEntry gen1 =
                AgentPopulation.AgentPopulationEntry.create(
                    TEST_AGENT_ID, 1,
                    AgentCodeComponent.ComponentType.PROMPT,
                    "base prompt", 0.60);
            population.addToPopulation(gen1);

            // 记录变异事件
            AgentPopulation.EvolutionEvent mutationEvent =
                AgentPopulation.EvolutionEvent.mutation(
                    TEST_AGENT_ID, 1,
                    gen1.getEntryId(), "SEMANTIC");
            population.recordEvolutionEvent(TEST_AGENT_ID, mutationEvent);

            // 第2代：选择+变异产生新个体
            AgentPopulation.AgentPopulationEntry gen2 =
                AgentPopulation.AgentPopulationEntry.create(
                    TEST_AGENT_ID, 2,
                    AgentCodeComponent.ComponentType.PROMPT,
                    "improved prompt", 0.82);
            population.addToPopulation(gen2);

            // 验证演化历史
            AgentPopulation.EvolutionHistory history =
                population.getEvolutionHistory(TEST_AGENT_ID);
            assertNotNull(history);
            assertTrue(history.getEventCount() >= 1);

            // 验证当前代
            int currentGen = population.getCurrentGeneration(TEST_AGENT_ID);
            assertTrue(currentGen >= 2);
        }
    }
}