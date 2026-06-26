package com.weiransoft.woagent.core.evolution;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 进化引擎主控制器
 *
 * 协调整个进化流程：
 * 1. 选择父辈 Agent
 * 2. 变异生成新组件
 * 3. 评估性能
 * 4. 更新种群
 *
 * @author WoAgent Team
 * @version 1.0
 */
@Component
public class EvolutionEngine {

    private static final Logger logger = LoggerFactory.getLogger(EvolutionEngine.class);

    private final AgentCodePool codePool;
    private final AgentPopulation population;
    private final Mutator mutator;
    private final Evaluator evaluator;
    private final Selector selector;

    @Autowired
    public EvolutionEngine(
            AgentCodePool codePool,
            AgentPopulation population,
            Mutator mutator,
            Evaluator evaluator,
            Selector selector) {
        this.codePool = codePool;
        this.population = population;
        this.mutator = mutator;
        this.evaluator = evaluator;
        this.selector = selector;
        logger.info("EvolutionEngine 初始化完成");
    }

    /**
     * 执行一轮进化
     *
     * @param agentId Agent ID
     * @param config 进化配置
     * @return 进化结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "执行进化: agentId=#agentId",
            recordParameters = true,
            recordDuration = true,
            source = "evolution-engine"
    )
    public Mono<EvolutionResult> evolve(String agentId, EvolutionConfig config) {
        return Mono.fromCallable(() -> {
            logger.info("开始进化: agentId={}, generation={}", agentId, population.getCurrentGeneration(agentId));

            EvolutionResult result = new EvolutionResult();
            result.setAgentId(agentId);
            result.setGeneration(population.getNextGeneration(agentId));

            // 1. 选择父辈
            List<AgentPopulation.AgentPopulationEntry> parents = selectParents(agentId, config);
            result.setParentCount(parents.size());

            // 2. 变异生成新组件
            List<AgentCodeComponent> mutants = mutateComponents(parents, config);
            result.setMutantCount(mutants.size());

            // 3. 评估性能
            Map<String, Double> scores = evaluateComponents(mutants, config);
            result.setEvaluationScores(scores);

            // 4. 更新种群
            updatePopulation(agentId, mutants, scores, result.getGeneration());

            // 5. 记录进化事件
            recordEvolutionEvent(agentId, result);

            logger.info("进化完成: agentId={}, generation={}, mutants={}",
                    agentId, result.getGeneration(), mutants.size());

            return result;
        });
    }

    /**
     * 选择父辈组件
     */
    private List<AgentPopulation.AgentPopulationEntry> selectParents(String agentId, EvolutionConfig config) {
        int parentCount = config.getParentCount() > 0 ? config.getParentCount() : population.getTopN();
        return population.selectParents(agentId, parentCount);
    }

    /**
     * 变异组件
     */
    private List<AgentCodeComponent> mutateComponents(
            List<AgentPopulation.AgentPopulationEntry> parents,
            EvolutionConfig config) {

        List<AgentCodeComponent> mutants = new ArrayList<>();
        for (AgentPopulation.AgentPopulationEntry parent : parents) {
            AgentCodeComponent component = codePool.getComponent(parent.getEntryId());
            if (component == null) {
                // 从内容重建组件
                component = AgentCodeComponentFactory.createComponent(
                        parent.getComponentType(),
                        parent.getEntryId());
                component.setContent(parent.getComponentContent());
            }

            // 生成变异体
            AgentCodeComponent mutant = mutator.mutate(component);
            mutants.add(mutant);
        }
        return mutants;
    }

    /**
     * 评估组件性能
     */
    private Map<String, Double> evaluateComponents(
            List<AgentCodeComponent> components,
            EvolutionConfig config) {

        Map<String, Double> scores = new HashMap<>();

        // 创建评估上下文
        Evaluator.EvaluationContext context = Evaluator.EvaluationContext.builder().build();

        for (AgentCodeComponent component : components) {
            Evaluator.EvaluationResult result = evaluator.evaluate(component, context);
            double score = result.getOverallScore();
            scores.put(component.getComponentId(), score);
            codePool.updatePerformance(component.getComponentId(), score);
        }
        return scores;
    }

    /**
     * 更新种群
     */
    private void updatePopulation(
            String agentId,
            List<AgentCodeComponent> mutants,
            Map<String, Double> scores,
            int generation) {

        for (AgentCodeComponent mutant : mutants) {
            // 添加到代码池
            codePool.addComponent(mutant);

            // 添加到种群
            AgentPopulation.AgentPopulationEntry entry =
                    AgentPopulation.AgentPopulationEntry.create(
                            agentId,
                            generation,
                            mutant.getComponentType(),
                            mutant.getContent(),
                            scores.get(mutant.getComponentId())
                    );
            population.addToPopulation(entry);
        }
    }

    /**
     * 记录进化事件
     */
    private void recordEvolutionEvent(String agentId, EvolutionResult result) {
        AgentPopulation.EvolutionEvent event = new AgentPopulation.EvolutionEvent();
        event.setEventType("EVOLUTION_CYCLE");
        event.setGeneration(result.getGeneration());
        event.addDetail("parentCount", result.getParentCount());
        event.addDetail("mutantCount", result.getMutantCount());
        event.addDetail("avgScore", result.getAverageScore());

        population.recordEvolutionEvent(agentId, event);
    }

    /**
     * 获取进化统计
     */
    public Mono<EvolutionStatistics> getStatistics(String agentId) {
        return Mono.fromCallable(() -> {
            EvolutionStatistics stats = new EvolutionStatistics();
            stats.setAgentId(agentId);
            stats.setCurrentGeneration(population.getCurrentGeneration(agentId));
            stats.setPopulationSize(population.getPopulationSize(agentId));
            stats.setDiversityIndex(population.getDiversityIndex(agentId));

            AgentPopulation.PopulationStatistics popStats = population.getStatistics(agentId);
            stats.setAveragePerformance(popStats.getAveragePerformance());
            stats.setBestPerformance(popStats.getBestPerformance());

            return stats;
        });
    }

    /**
     * 进化配置
     */
    public static class EvolutionConfig {
        private int parentCount = 10;
        private double mutationRate = 0.1;
        private Map<String, Object> evaluationCriteria = new HashMap<>();

        public int getParentCount() {
            return parentCount;
        }

        public void setParentCount(int parentCount) {
            this.parentCount = parentCount;
        }

        public double getMutationRate() {
            return mutationRate;
        }

        public void setMutationRate(double mutationRate) {
            this.mutationRate = mutationRate;
        }

        public Map<String, Object> getEvaluationCriteria() {
            return evaluationCriteria;
        }

        public void setEvaluationCriteria(Map<String, Object> evaluationCriteria) {
            this.evaluationCriteria = evaluationCriteria;
        }
    }

    /**
     * 进化结果
     */
    public static class EvolutionResult {
        private String agentId;
        private int generation;
        private int parentCount;
        private int mutantCount;
        private Map<String, Double> evaluationScores;

        public String getAgentId() {
            return agentId;
        }

        public void setAgentId(String agentId) {
            this.agentId = agentId;
        }

        public int getGeneration() {
            return generation;
        }

        public void setGeneration(int generation) {
            this.generation = generation;
        }

        public int getParentCount() {
            return parentCount;
        }

        public void setParentCount(int parentCount) {
            this.parentCount = parentCount;
        }

        public int getMutantCount() {
            return mutantCount;
        }

        public void setMutantCount(int mutantCount) {
            this.mutantCount = mutantCount;
        }

        public Map<String, Double> getEvaluationScores() {
            return evaluationScores;
        }

        public void setEvaluationScores(Map<String, Double> evaluationScores) {
            this.evaluationScores = evaluationScores;
        }

        public double getAverageScore() {
            if (evaluationScores == null || evaluationScores.isEmpty()) {
                return 0.0;
            }
            return evaluationScores.values().stream()
                    .mapToDouble(Double::doubleValue)
                    .average()
                    .orElse(0.0);
        }
    }

    /**
     * 进化统计
     */
    public static class EvolutionStatistics {
        private String agentId;
        private int currentGeneration;
        private int populationSize;
        private double diversityIndex;
        private double averagePerformance;
        private double bestPerformance;

        public String getAgentId() {
            return agentId;
        }

        public void setAgentId(String agentId) {
            this.agentId = agentId;
        }

        public int getCurrentGeneration() {
            return currentGeneration;
        }

        public void setCurrentGeneration(int currentGeneration) {
            this.currentGeneration = currentGeneration;
        }

        public int getPopulationSize() {
            return populationSize;
        }

        public void setPopulationSize(int populationSize) {
            this.populationSize = populationSize;
        }

        public double getDiversityIndex() {
            return diversityIndex;
        }

        public void setDiversityIndex(double diversityIndex) {
            this.diversityIndex = diversityIndex;
        }

        public double getAveragePerformance() {
            return averagePerformance;
        }

        public void setAveragePerformance(double averagePerformance) {
            this.averagePerformance = averagePerformance;
        }

        public double getBestPerformance() {
            return bestPerformance;
        }

        public void setBestPerformance(double bestPerformance) {
            this.bestPerformance = bestPerformance;
        }
    }
}
