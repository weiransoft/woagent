package com.weiransoft.woagent.core.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 进化性能指标服务
 *
 * 扩展MetricsService，支持自改进架构的进化性能追踪。
 * 提供变异、评估、选择等环节的指标记录。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Service
public class EvolutionMetricsService {

    private static final Logger logger = LoggerFactory.getLogger(EvolutionMetricsService.class);

    private final MetricsService metricsService;

    /**
     * 进化指标计数器
     */
    private final Map<String, AtomicLong> counters;

    /**
     * 进化指标定时器
     */
    private final Map<String, List<Long>> timers;

    /**
     * 进化指标 gauges
     */
    private final Map<String, Double> gauges;

    /**
     * 构造函数
     *
     * @param metricsService 基础指标服务
     */
    @Autowired(required = false)
    public EvolutionMetricsService(MetricsService metricsService) {
        this.metricsService = metricsService;
        this.counters = new ConcurrentHashMap<>();
        this.timers = new ConcurrentHashMap<>();
        this.gauges = new ConcurrentHashMap<>();
        logger.info("EvolutionMetricsService初始化完成");
    }

    /**
     * 记录变异尝试次数
     *
     * @param componentType 组件类型
     */
    public void recordMutationAttempt(String componentType) {
        String key = "evolution.mutation.attempt." + componentType;
        incrementCounter(key);
        recordMetric("evolution.mutation.attempt", 1, "type", componentType);
    }

    /**
     * 记录变异成功次数
     *
     * @param componentType 组件类型
     */
    public void recordMutationSuccess(String componentType) {
        String key = "evolution.mutation.success." + componentType;
        incrementCounter(key);
        recordMetric("evolution.mutation.success", 1, "type", componentType);
    }

    /**
     * 记录变异失败次数
     *
     * @param componentType 组件类型
     * @param reason 失败原因
     */
    public void recordMutationFailure(String componentType, String reason) {
        String key = "evolution.mutation.failure." + componentType;
        incrementCounter(key);
        recordMetric("evolution.mutation.failure", 1, "type", componentType, "reason", reason);
    }

    /**
     * 记录评估次数
     *
     * @param componentType 组件类型
     */
    public void recordEvaluation(String componentType) {
        String key = "evolution.evaluation." + componentType;
        incrementCounter(key);
        recordMetric("evolution.evaluation", 1, "type", componentType);
    }

    /**
     * 记录选择次数
     *
     * @param strategy 选择策略
     */
    public void recordSelection(String strategy) {
        String key = "evolution.selection." + strategy;
        incrementCounter(key);
        recordMetric("evolution.selection", 1, "strategy", strategy);
    }

    /**
     * 记录变异分数提升
     *
     * @param componentId 组件ID
     * @param oldScore 旧分数
     * @param newScore 新分数
     */
    public void recordScoreImprovement(String componentId, double oldScore, double newScore) {
        double improvement = newScore - oldScore;
        recordMetric("evolution.score.improvement", improvement, "componentId", componentId);

        if (newScore > oldScore) {
            incrementCounter("evolution.score.improvement.positive");
        } else if (newScore < oldScore) {
            incrementCounter("evolution.score.improvement.negative");
        } else {
            incrementCounter("evolution.score.improvement.neutral");
        }
    }

    /**
     * 记录适应度
     *
     * @param agentId Agent ID
     * @param generation 代数
     * @param fitness 适应度
     */
    public void recordFitness(String agentId, int generation, double fitness) {
        recordMetric("evolution.fitness", fitness, "agentId", agentId, "generation", String.valueOf(generation));
        setGauge("evolution.fitness.latest." + agentId, fitness);
    }

    /**
     * 记录收敛速度
     *
     * @param agentId Agent ID
     * @param iterationsToConverge 收敛所需迭代次数
     */
    public void recordConvergenceSpeed(String agentId, int iterationsToConverge) {
        recordMetric("evolution.convergence.speed", iterationsToConverge, "agentId", agentId);
    }

    /**
     * 记录种群多样性指数
     *
     * @param populationId 种群ID
     * @param diversityIndex 多样性指数
     */
    public void recordDiversityIndex(String populationId, double diversityIndex) {
        recordMetric("evolution.diversity", diversityIndex, "populationId", populationId);
        setGauge("evolution.diversity.latest." + populationId, diversityIndex);
    }

    /**
     * 记录安全拦截事件
     *
     * @param reason 拦截原因
     */
    public void recordSecurityBlock(String reason) {
        incrementCounter("evolution.security.block");
        recordMetric("evolution.security.block", 1, "reason", reason);
    }

    /**
     * 记录作弊检测事件
     *
     * @param agentId Agent ID
     * @param cheatingType 作弊类型
     */
    public void recordCheatingDetection(String agentId, String cheatingType) {
        incrementCounter("evolution.cheating.detected");
        recordMetric("evolution.cheating.detected", 1, "agentId", agentId, "type", cheatingType);
    }

    /**
     * 记录资源消耗
     *
     * @param resourceType 资源类型（cpu/memory/time）
     * @param amount 消耗量
     */
    public void recordResourceConsumption(String resourceType, double amount) {
        String key = "evolution.resource." + resourceType;
        incrementGauge(key, amount);
        recordMetric(key, amount);
    }

    /**
     * 记录变异代数
     *
     * @param agentId Agent ID
     * @param generation 代数
     */
    public void recordGeneration(String agentId, int generation) {
        setGauge("evolution.generation." + agentId, generation);
        recordMetric("evolution.generation", generation, "agentId", agentId);
    }

    /**
     * 记录变异持续时间
     *
     * @param durationMs 持续时间（毫秒）
     */
    public void recordMutationDuration(long durationMs) {
        addTimer("evolution.mutation.duration", durationMs);
    }

    /**
     * 记录评估持续时间
     *
     * @param durationMs 持续时间（毫秒）
     */
    public void recordEvaluationDuration(long durationMs) {
        addTimer("evolution.evaluation.duration", durationMs);
    }

    /**
     * 记录选择持续时间
     *
     * @param durationMs 持续时间（毫秒）
     */
    public void recordSelectionDuration(long durationMs) {
        addTimer("evolution.selection.duration", durationMs);
    }

    /**
     * 获取进化统计信息
     *
     * @return 统计信息映射
     */
    public Map<String, Object> getEvolutionStatistics() {
        Map<String, Object> stats = new HashMap<>();

        stats.put("totalMutationAttempts", getCounter("evolution.mutation.attempt.all"));
        stats.put("totalMutationSuccesses", getCounter("evolution.mutation.success.all"));
        stats.put("totalEvaluations", getCounter("evolution.evaluation.all"));
        stats.put("totalSelections", getCounter("evolution.selection.all"));
        stats.put("totalSecurityBlocks", getCounter("evolution.security.block"));
        stats.put("totalCheatingDetections", getCounter("evolution.cheating.detected"));

        stats.put("mutationSuccessRate", calculateMutationSuccessRate());
        stats.put("averageFitness", calculateAverageFitness());
        stats.put("averageDiversityIndex", calculateAverageDiversityIndex());

        return stats;
    }

    /**
     * 获取变异成功率
     */
    private double calculateMutationSuccessRate() {
        long attempts = getCounter("evolution.mutation.attempt.all");
        long successes = getCounter("evolution.mutation.success.all");
        if (attempts == 0) {
            return 0.0;
        }
        return (double) successes / attempts;
    }

    /**
     * 计算平均适应度
     */
    private double calculateAverageFitness() {
        List<Double> fitnessValues = gauges.entrySet().stream()
                .filter(e -> e.getKey().startsWith("evolution.fitness.latest."))
                .map(Map.Entry::getValue)
                .toList();

        if (fitnessValues.isEmpty()) {
            return 0.0;
        }
        return fitnessValues.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    /**
     * 计算平均多样性指数
     */
    private double calculateAverageDiversityIndex() {
        List<Double> diversityValues = gauges.entrySet().stream()
                .filter(e -> e.getKey().startsWith("evolution.diversity.latest."))
                .map(Map.Entry::getValue)
                .toList();

        if (diversityValues.isEmpty()) {
            return 0.0;
        }
        return diversityValues.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
    }

    /**
     * 递增计数器
     */
    private void incrementCounter(String key) {
        counters.computeIfAbsent(key, k -> new AtomicLong(0)).incrementAndGet();
    }

    /**
     * 获取计数器值
     */
    private long getCounter(String key) {
        AtomicLong counter = counters.get(key);
        return counter != null ? counter.get() : 0;
    }

    /**
     * 添加定时器记录
     */
    private void addTimer(String key, long value) {
        timers.computeIfAbsent(key, k -> Collections.synchronizedList(new ArrayList<>()))
                .add(value);

        if (metricsService != null) {
            metricsService.recordMetric(key, value);
        }
    }

    /**
     * 记录指标
     *
     * @param name 指标名称
     * @param value 指标值
     * @param tags 标签键值对
     */
    public void recordMetric(String name, double value, String... tags) {
        if (metricsService != null) {
            metricsService.recordMetric(name, value, tags);
        }
    }

    /**
     * 设置gauge值
     */
    private void setGauge(String key, double value) {
        gauges.put(key, value);
    }

    /**
     * 递增gauge值
     */
    private void incrementGauge(String key, double delta) {
        gauges.merge(key, delta, Double::sum);
    }

    /**
     * 重置所有指标
     */
    public void resetAll() {
        counters.clear();
        timers.clear();
        gauges.clear();
        logger.info("EvolutionMetricsService所有指标已重置");
    }
}
