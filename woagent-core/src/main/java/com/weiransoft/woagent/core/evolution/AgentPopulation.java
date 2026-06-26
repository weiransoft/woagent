package com.weiransoft.woagent.core.evolution;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * Agent种群管理器
 *
 * 模拟生物进化机制，管理Agent的种群进化：
 * 1. 维持Agent种群 - 保存历史版本的Agent
 * 2. 选择优秀父辈 - 按性能排序，选择Top-N进行变异
 * 3. 记录进化历史 - 追踪每代变异和性能变化
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Component
public class AgentPopulation {

    private static final Logger logger = LoggerFactory.getLogger(AgentPopulation.class);

    /**
     * 默认最大种群规模
     */
    private static final int DEFAULT_MAX_POPULATION_SIZE = 1000;

    /**
     * 默认最大代数
     */
    private static final int DEFAULT_MAX_GENERATIONS = 100;

    /**
     * 默认Top-N选择数量
     */
    private static final int DEFAULT_TOP_N = 10;

    /**
     * Agent版本仓库
     */
    private final AgentVersionRepository agentVersionRepository;

    /**
     * 种群存储：agentId -> AgentPopulationEntry列表
     */
    private final Map<String, List<AgentPopulationEntry>> population;

    /**
     * 当前代数追踪：agentId -> currentGeneration
     */
    private final Map<String, Integer> generationTracker;

    /**
     * 进化历史：agentId -> EvolutionHistory
     */
    private final Map<String, EvolutionHistory> evolutionHistories;

    /**
     * 多样性指数缓存：agentId -> diversityIndex
     */
    private final Map<String, Double> diversityIndexCache;

    /**
     * 最大种群规模
     */
    private int maxPopulationSize;

    /**
     * 最大代数
     */
    private int maxGenerations;

    /**
     * Top-N选择数量
     */
    private int topN;

    /**
     * 构造函数（无数据库依赖）
     */
    public AgentPopulation() {
        this(null);
    }

    /**
     * 构造函数
     */
    @Autowired(required = false)
    public AgentPopulation(AgentVersionRepository agentVersionRepository) {
        this.agentVersionRepository = agentVersionRepository;
        this.population = new ConcurrentHashMap<>();
        this.generationTracker = new ConcurrentHashMap<>();
        this.evolutionHistories = new ConcurrentHashMap<>();
        this.diversityIndexCache = new ConcurrentHashMap<>();
        this.maxPopulationSize = DEFAULT_MAX_POPULATION_SIZE;
        this.maxGenerations = DEFAULT_MAX_GENERATIONS;
        this.topN = DEFAULT_TOP_N;
        if (agentVersionRepository != null) {
            logger.info("AgentPopulation初始化完成，最大种群规模: {}, 最大代数: {}, Top-N: {}",
                    maxPopulationSize, maxGenerations, topN);
        } else {
            logger.warn("AgentPopulation初始化完成（无数据库模式），部分功能不可用");
        }
    }

    /**
     * 添加Agent到种群
     *
     * @param entry Agent种群条目
     * @return 是否添加成功
     */
    public boolean addToPopulation(AgentPopulationEntry entry) {
        if (entry == null || entry.getAgentId() == null) {
            logger.warn("尝试添加空条目或无Agent ID的条目");
            return false;
        }

        String agentId = entry.getAgentId();
        population.computeIfAbsent(agentId, k -> Collections.synchronizedList(new ArrayList<>()));

        List<AgentPopulationEntry> entries = population.get(agentId);

        synchronized (entries) {
            if (entries.size() >= maxPopulationSize) {
                evictLowPerformers(entries, entries.size() / 10);
            }

            entries.add(entry);
            updateGenerationTracker(agentId, entry.getGeneration());

            logger.debug("Agent已添加到种群: agentId={}, generation={}, performance={}",
                    agentId, entry.getGeneration(), entry.getPerformanceScore());
        }

        updateDiversityIndex(agentId);
        return true;
    }

    /**
     * 批量添加Agent到种群
     *
     * @param entries Agent种群条目列表
     * @return 成功添加的数量
     */
    public int addBatchToPopulation(List<AgentPopulationEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return 0;
        }

        int successCount = 0;
        for (AgentPopulationEntry entry : entries) {
            if (addToPopulation(entry)) {
                successCount++;
            }
        }

        logger.info("批量添加Agent到种群: 成功={}, 总数={}", successCount, entries.size());
        return successCount;
    }

    /**
     * 获取种群中所有Agent
     *
     * @param agentId Agent ID
     * @return Agent种群条目列表
     */
    public List<AgentPopulationEntry> getPopulation(String agentId) {
        List<AgentPopulationEntry> entries = population.get(agentId);
        if (entries == null) {
            return Collections.emptyList();
        }
        return new ArrayList<>(entries);
    }

    /**
     * 获取指定代数的Agent
     *
     * @param agentId Agent ID
     * @param generation 代数
     * @return 该代数的Agent列表
     */
    public List<AgentPopulationEntry> getByGeneration(String agentId, int generation) {
        List<AgentPopulationEntry> entries = population.get(agentId);
        if (entries == null) {
            return Collections.emptyList();
        }

        return entries.stream()
                .filter(e -> e.getGeneration() == generation)
                .collect(Collectors.toList());
    }

    /**
     * 选择性能最优的N个Agent
     *
     * @param agentId Agent ID
     * @param count 选择数量
     * @return 最优Agent列表
     */
    public List<AgentPopulationEntry> selectTopPerformers(String agentId, int count) {
        List<AgentPopulationEntry> entries = population.get(agentId);
        if (entries == null || entries.isEmpty()) {
            logger.warn("种群为空或不存在: agentId={}", agentId);
            return Collections.emptyList();
        }

        int actualCount = Math.min(count, entries.size());

        return entries.stream()
                .sorted((e1, e2) -> Double.compare(
                        e2.getPerformanceScore() != null ? e2.getPerformanceScore() : 0.0,
                        e1.getPerformanceScore() != null ? e1.getPerformanceScore() : 0.0))
                .limit(actualCount)
                .collect(Collectors.toList());
    }

    /**
     * 选择父辈Agent用于变异
     *
     * @param agentId Agent ID
     * @param count 选择数量
     * @return 父辈Agent列表
     */
    public List<AgentPopulationEntry> selectParents(String agentId, int count) {
        List<AgentPopulationEntry> entries = population.get(agentId);
        if (entries == null || entries.isEmpty()) {
            logger.warn("种群为空或不存在，无法选择父辈: agentId={}", agentId);
            return Collections.emptyList();
        }

        int currentGen = getCurrentGeneration(agentId);
        if (currentGen <= 0) {
            logger.warn("Agent代数未知: agentId={}", agentId);
            return Collections.emptyList();
        }

        final int latestGen = currentGen;
        return entries.stream()
                .filter(e -> e.getGeneration() == latestGen)
                .sorted((e1, e2) -> Double.compare(
                        e2.getPerformanceScore() != null ? e2.getPerformanceScore() : 0.0,
                        e1.getPerformanceScore() != null ? e1.getPerformanceScore() : 0.0))
                .limit(count)
                .collect(Collectors.toList());
    }

    /**
     * 获取当前代数
     *
     * @param agentId Agent ID
     * @return 当前代数，如果不存在返回0
     */
    public int getCurrentGeneration(String agentId) {
        return generationTracker.getOrDefault(agentId, 0);
    }

    /**
     * 获取下一代数
     *
     * @param agentId Agent ID
     * @return 下一代数
     */
    public int getNextGeneration(String agentId) {
        return getCurrentGeneration(agentId) + 1;
    }

    /**
     * 更新代数追踪器
     */
    private void updateGenerationTracker(String agentId, int generation) {
        generationTracker.compute(agentId, (k, currentGen) -> {
            if (currentGen == null || generation > currentGen) {
                return generation;
            }
            return currentGen;
        });
    }

    /**
     * 获取进化历史
     *
     * @param agentId Agent ID
     * @return 进化历史
     */
    public EvolutionHistory getEvolutionHistory(String agentId) {
        return evolutionHistories.get(agentId);
    }

    /**
     * 记录进化事件
     *
     * @param agentId Agent ID
     * @param event 进化事件
     */
    public void recordEvolutionEvent(String agentId, EvolutionEvent event) {
        evolutionHistories.computeIfAbsent(agentId, k -> new EvolutionHistory(agentId));
        evolutionHistories.get(agentId).addEvent(event);
        logger.debug("进化事件已记录: agentId={}, eventType={}", agentId, event.getEventType());
    }

    /**
     * 淘汰低性能Agent
     */
    private void evictLowPerformers(List<AgentPopulationEntry> entries, int count) {
        if (entries.size() <= 1 || count <= 0) {
            return;
        }

        int actualCount = Math.min(count, entries.size() - 1);

        List<AgentPopulationEntry> toEvict = entries.stream()
                .sorted((e1, e2) -> Double.compare(
                        e1.getPerformanceScore() != null ? e1.getPerformanceScore() : 0.0,
                        e2.getPerformanceScore() != null ? e2.getPerformanceScore() : 0.0))
                .limit(actualCount)
                .collect(Collectors.toList());

        entries.removeAll(toEvict);

        logger.info("已淘汰{}个低性能Agent", toEvict.size());
    }

    /**
     * 更新多样性指数
     */
    private void updateDiversityIndex(String agentId) {
        List<AgentPopulationEntry> entries = population.get(agentId);
        if (entries == null || entries.size() < 2) {
            diversityIndexCache.put(agentId, 0.0);
            return;
        }

        double diversity = calculateDiversityIndex(entries);
        diversityIndexCache.put(agentId, diversity);
        logger.debug("多样性指数已更新: agentId={}, diversity={}", agentId, diversity);
    }

    /**
     * 计算多样性指数
     * 使用组件类型分布的香农熵作为多样性指标
     */
    private double calculateDiversityIndex(List<AgentPopulationEntry> entries) {
        if (entries == null || entries.isEmpty()) {
            return 0.0;
        }

        Map<AgentCodeComponent.ComponentType, Long> typeCount = new HashMap<>();
        for (AgentPopulationEntry entry : entries) {
            if (entry.getComponentType() != null) {
                typeCount.merge(entry.getComponentType(), 1L, Long::sum);
            }
        }

        if (typeCount.size() <= 1) {
            return 0.0;
        }

        double entropy = 0.0;
        double total = entries.size();

        for (Long count : typeCount.values()) {
            double p = count / total;
            if (p > 0) {
                entropy -= p * Math.log(p);
            }
        }

        double maxEntropy = Math.log(typeCount.size());
        return maxEntropy > 0 ? entropy / maxEntropy : 0.0;
    }

    /**
     * 获取多样性指数
     *
     * @param agentId Agent ID
     * @return 多样性指数
     */
    public double getDiversityIndex(String agentId) {
        return diversityIndexCache.getOrDefault(agentId, 0.0);
    }

    /**
     * 获取种群统计信息
     *
     * @param agentId Agent ID
     * @return 统计信息
     */
    public PopulationStatistics getStatistics(String agentId) {
        List<AgentPopulationEntry> entries = population.get(agentId);
        PopulationStatistics stats = new PopulationStatistics();
        stats.setAgentId(agentId);

        if (entries == null || entries.isEmpty()) {
            stats.setPopulationSize(0);
            stats.setCurrentGeneration(0);
            stats.setAveragePerformance(0.0);
            stats.setBestPerformance(0.0);
            stats.setWorstPerformance(0.0);
            stats.setDiversityIndex(0.0);
            return stats;
        }

        stats.setPopulationSize(entries.size());
        stats.setCurrentGeneration(getCurrentGeneration(agentId));
        stats.setDiversityIndex(getDiversityIndex(agentId));

        DoubleSummaryStatistics performanceStats = entries.stream()
                .mapToDouble(e -> e.getPerformanceScore() != null ? e.getPerformanceScore() : 0.0)
                .summaryStatistics();

        stats.setAveragePerformance(performanceStats.getAverage());
        stats.setBestPerformance(performanceStats.getMax());
        stats.setWorstPerformance(performanceStats.getMin());

        return stats;
    }

    /**
     * 获取种群规模
     *
     * @param agentId Agent ID
     * @return 种群规模
     */
    public int getPopulationSize(String agentId) {
        List<AgentPopulationEntry> entries = population.get(agentId);
        return entries != null ? entries.size() : 0;
    }

    /**
     * 清空种群
     *
     * @param agentId Agent ID
     */
    public void clearPopulation(String agentId) {
        population.remove(agentId);
        generationTracker.remove(agentId);
        evolutionHistories.remove(agentId);
        diversityIndexCache.remove(agentId);
        logger.info("种群已清空: agentId={}", agentId);
    }

    /**
     * 设置最大种群规模
     */
    public void setMaxPopulationSize(int maxPopulationSize) {
        if (maxPopulationSize > 0) {
            this.maxPopulationSize = maxPopulationSize;
            logger.info("最大种群规模已更新: {}", maxPopulationSize);
        }
    }

    /**
     * 设置最大代数
     */
    public void setMaxGenerations(int maxGenerations) {
        if (maxGenerations > 0) {
            this.maxGenerations = maxGenerations;
            logger.info("最大代数已更新: {}", maxGenerations);
        }
    }

    /**
     * 设置Top-N数量
     */
    public void setTopN(int topN) {
        if (topN > 0) {
            this.topN = topN;
            logger.info("Top-N数量已更新: {}", topN);
        }
    }

    /**
     * 获取Top-N数量
     */
    public int getTopN() {
        return topN;
    }

    /**
     * Agent种群条目
     */
    public static class AgentPopulationEntry {
        private String entryId;
        private String agentId;
        private int generation;
        private AgentCodeComponent.ComponentType componentType;
        private String componentContent;
        private Double performanceScore;
        private Instant createdAt;
        private Instant evaluatedAt;
        private Map<String, Object> metadata;

        public AgentPopulationEntry() {
            this.createdAt = Instant.now();
            this.metadata = new HashMap<>();
        }

        public static AgentPopulationEntry create(
                String agentId,
                int generation,
                AgentCodeComponent.ComponentType componentType,
                String componentContent,
                Double performanceScore) {
            AgentPopulationEntry entry = new AgentPopulationEntry();
            entry.setEntryId(UUID.randomUUID().toString());
            entry.setAgentId(agentId);
            entry.setGeneration(generation);
            entry.setComponentType(componentType);
            entry.setComponentContent(componentContent);
            entry.setPerformanceScore(performanceScore);
            return entry;
        }

        public String getEntryId() {
            return entryId;
        }

        public void setEntryId(String entryId) {
            this.entryId = entryId;
        }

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

        public AgentCodeComponent.ComponentType getComponentType() {
            return componentType;
        }

        public void setComponentType(AgentCodeComponent.ComponentType componentType) {
            this.componentType = componentType;
        }

        public String getComponentContent() {
            return componentContent;
        }

        public void setComponentContent(String componentContent) {
            this.componentContent = componentContent;
        }

        public Double getPerformanceScore() {
            return performanceScore;
        }

        public void setPerformanceScore(Double performanceScore) {
            this.performanceScore = performanceScore;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public void setCreatedAt(Instant createdAt) {
            this.createdAt = createdAt;
        }

        public Instant getEvaluatedAt() {
            return evaluatedAt;
        }

        public void setEvaluatedAt(Instant evaluatedAt) {
            this.evaluatedAt = evaluatedAt;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void setMetadata(Map<String, Object> metadata) {
            this.metadata = metadata;
        }

        public void addMetadata(String key, Object value) {
            this.metadata.put(key, value);
        }
    }

    /**
     * 进化历史
     */
    public static class EvolutionHistory {
        private final String agentId;
        private final List<EvolutionEvent> events;
        private Instant createdAt;
        private Instant lastUpdatedAt;

        public EvolutionHistory(String agentId) {
            this.agentId = agentId;
            this.events = Collections.synchronizedList(new ArrayList<>());
            this.createdAt = Instant.now();
            this.lastUpdatedAt = Instant.now();
        }

        public void addEvent(EvolutionEvent event) {
            events.add(event);
            lastUpdatedAt = Instant.now();
        }

        public String getAgentId() {
            return agentId;
        }

        public List<EvolutionEvent> getEvents() {
            return new ArrayList<>(events);
        }

        public List<EvolutionEvent> getEventsByType(String eventType) {
            return events.stream()
                    .filter(e -> e.getEventType().equals(eventType))
                    .collect(Collectors.toList());
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public Instant getLastUpdatedAt() {
            return lastUpdatedAt;
        }

        public int getEventCount() {
            return events.size();
        }
    }

    /**
     * 进化事件
     */
    public static class EvolutionEvent {
        private String eventId;
        private String eventType;
        private int generation;
        private String componentId;
        private Double scoreBefore;
        private Double scoreAfter;
        private String mutationType;
        private Instant timestamp;
        private Map<String, Object> details;

        public EvolutionEvent() {
            this.eventId = UUID.randomUUID().toString();
            this.timestamp = Instant.now();
            this.details = new HashMap<>();
        }

        public static EvolutionEvent mutation(String agentId, int generation,
                                             String componentId, String mutationType) {
            EvolutionEvent event = new EvolutionEvent();
            event.setEventType("MUTATION");
            event.setGeneration(generation);
            event.setComponentId(componentId);
            event.setMutationType(mutationType);
            event.addDetail("agentId", agentId);
            return event;
        }

        public static EvolutionEvent selection(String agentId, int generation,
                                              String componentId) {
            EvolutionEvent event = new EvolutionEvent();
            event.setEventType("SELECTION");
            event.setGeneration(generation);
            event.setComponentId(componentId);
            event.addDetail("agentId", agentId);
            return event;
        }

        public static EvolutionEvent evaluation(String agentId, int generation,
                                                 String componentId, Double score) {
            EvolutionEvent event = new EvolutionEvent();
            event.setEventType("EVALUATION");
            event.setGeneration(generation);
            event.setComponentId(componentId);
            event.setScoreAfter(score);
            event.addDetail("agentId", agentId);
            return event;
        }

        public String getEventId() {
            return eventId;
        }

        public void setEventId(String eventId) {
            this.eventId = eventId;
        }

        public String getEventType() {
            return eventType;
        }

        public void setEventType(String eventType) {
            this.eventType = eventType;
        }

        public int getGeneration() {
            return generation;
        }

        public void setGeneration(int generation) {
            this.generation = generation;
        }

        public String getComponentId() {
            return componentId;
        }

        public void setComponentId(String componentId) {
            this.componentId = componentId;
        }

        public Double getScoreBefore() {
            return scoreBefore;
        }

        public void setScoreBefore(Double scoreBefore) {
            this.scoreBefore = scoreBefore;
        }

        public Double getScoreAfter() {
            return scoreAfter;
        }

        public void setScoreAfter(Double scoreAfter) {
            this.scoreAfter = scoreAfter;
        }

        public String getMutationType() {
            return mutationType;
        }

        public void setMutationType(String mutationType) {
            this.mutationType = mutationType;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }

        public Map<String, Object> getDetails() {
            return details;
        }

        public void setDetails(Map<String, Object> details) {
            this.details = details;
        }

        public void addDetail(String key, Object value) {
            this.details.put(key, value);
        }
    }

    /**
     * 种群统计信息
     */
    public static class PopulationStatistics {
        private String agentId;
        private int populationSize;
        private int currentGeneration;
        private double averagePerformance;
        private double bestPerformance;
        private double worstPerformance;
        private double diversityIndex;

        public String getAgentId() {
            return agentId;
        }

        public void setAgentId(String agentId) {
            this.agentId = agentId;
        }

        public int getPopulationSize() {
            return populationSize;
        }

        public void setPopulationSize(int populationSize) {
            this.populationSize = populationSize;
        }

        public int getCurrentGeneration() {
            return currentGeneration;
        }

        public void setCurrentGeneration(int currentGeneration) {
            this.currentGeneration = currentGeneration;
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

        public double getWorstPerformance() {
            return worstPerformance;
        }

        public void setWorstPerformance(double worstPerformance) {
            this.worstPerformance = worstPerformance;
        }

        public double getDiversityIndex() {
            return diversityIndex;
        }

        public void setDiversityIndex(double diversityIndex) {
            this.diversityIndex = diversityIndex;
        }
    }
}
