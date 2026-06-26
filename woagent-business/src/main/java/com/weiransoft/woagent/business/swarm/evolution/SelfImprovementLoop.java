package com.weiransoft.woagent.business.swarm.evolution;

import com.weiransoft.woagent.core.evolution.*;
import com.weiransoft.woagent.core.observability.EvolutionMetricsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * 自改进循环控制器
 *
 * 核心功能：
 * 1. 协调变异-评估-选择的完整循环
 * 2. 管理进化迭代和收敛判定
 * 3. 与Swarm集成，支持MetaAgent角色
 *
 * 根据HyperAgents论文，实现自参考的Agent改进循环：
 * - TaskAgent：执行具体任务
 * - MetaAgent：协调改进循环（当前类）
 * - PerformanceTracker：记录性能数据
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Component
public class SelfImprovementLoop {

    private static final Logger logger = LoggerFactory.getLogger(SelfImprovementLoop.class);

    /**
     * 默认最大迭代次数
     */
    private static final int DEFAULT_MAX_ITERATIONS = 100;

    /**
     * 默认收敛阈值
     */
    private static final double DEFAULT_CONVERGENCE_THRESHOLD = 0.01;

    /**
     * 默认变异数量
     */
    private static final int DEFAULT_MUTATION_COUNT = 10;

    /**
     * 默认选择数量
     */
    private static final int DEFAULT_SELECTION_COUNT = 5;

    /**
     * 变异器
     */
    private final Mutator mutator;

    /**
     * 评估器
     */
    private final Evaluator evaluator;

    /**
     * 选择器
     */
    private final Selector selector;

    /**
     * Agent代码池
     */
    private final AgentCodePool agentCodePool;

    /**
     * 进化指标服务
     */
    private final EvolutionMetricsService metricsService;

    /**
     * 最大迭代次数
     */
    private int maxIterations;

    /**
     * 收敛阈值
     */
    private double convergenceThreshold;

    /**
     * 当前迭代次数
     */
    private final AtomicInteger currentIteration;

    /**
     * 循环是否运行中
     */
    private final AtomicBoolean isRunning;

    /**
     * 上一次最佳分数
     */
    private double lastBestScore;

    /**
     * 收敛计数器
     */
    private int convergenceCount;

    /**
     * 构造函数
     */
    @Autowired
    public SelfImprovementLoop(
            Mutator mutator,
            Evaluator evaluator,
            Selector selector,
            AgentCodePool agentCodePool,
            EvolutionMetricsService metricsService) {
        this.mutator = mutator;
        this.evaluator = evaluator;
        this.selector = selector;
        this.agentCodePool = agentCodePool;
        this.metricsService = metricsService;
        this.maxIterations = DEFAULT_MAX_ITERATIONS;
        this.convergenceThreshold = DEFAULT_CONVERGENCE_THRESHOLD;
        this.currentIteration = new AtomicInteger(0);
        this.isRunning = new AtomicBoolean(false);
        this.lastBestScore = 0.0;
        this.convergenceCount = 0;

        this.selector.setPerformanceProvider(componentId -> agentCodePool.getPerformance(componentId));

        logger.info("SelfImprovementLoop初始化完成，最大迭代次数: {}, 收敛阈值: {}",
                maxIterations, convergenceThreshold);
    }

    /**
     * 执行单次改进迭代
     *
     * 完整的变异-评估-选择循环
     *
     * @param agentId Agent ID
     * @param context 评估上下文
     * @return 改进结果
     */
    public ImprovementResult executeIteration(String agentId, Evaluator.EvaluationContext context) {
        if (agentId == null || agentId.isEmpty()) {
            throw new IllegalArgumentException("Agent ID不能为空");
        }

        int iteration = currentIteration.incrementAndGet();
        long startTime = System.currentTimeMillis();

        logger.info("开始执行改进迭代: iteration={}, agentId={}", iteration, agentId);

        try {
            List<AgentCodeComponent> candidates = new ArrayList<>();
            for (AgentCodeComponent.ComponentType type : AgentCodeComponent.ComponentType.values()) {
                candidates.addAll(agentCodePool.getComponentsByType(type));
            }
            if (candidates.isEmpty()) {
                logger.warn("Agent没有可改进的组件: agentId={}", agentId);
                return new ImprovementResult(iteration, false, 0.0, 0, "无可用组件");
            }

            List<AgentCodeComponent> parents = selector.selectParents(candidates, DEFAULT_SELECTION_COUNT);
            if (parents.isEmpty()) {
                logger.warn("选择器未返回父辈组件");
                return new ImprovementResult(iteration, false, lastBestScore, 0, "选择失败");
            }

            List<AgentCodeComponent> mutated = mutator.mutateBatch(parents, DEFAULT_MUTATION_COUNT);

            List<Evaluator.EvaluationResult> evaluationResults = evaluator.evaluateBatch(mutated, context);

            List<AgentCodeComponent> selected = selectTopPerformers(mutated, evaluationResults,
                    Math.min(DEFAULT_SELECTION_COUNT, mutated.size()));

            for (AgentCodeComponent component : selected) {
                agentCodePool.addComponent(component);
            }

            double currentBest = evaluationResults.stream()
                    .mapToDouble(Evaluator.EvaluationResult::getOverallScore)
                    .max()
                    .orElse(lastBestScore);

            boolean improved = currentBest > lastBestScore;
            if (improved) {
                lastBestScore = currentBest;
                convergenceCount = 0;
            } else {
                convergenceCount++;
            }

            long duration = System.currentTimeMillis() - startTime;

            metricsService.recordMetric("improvement_iteration_duration", (double) duration);
            metricsService.recordMetric("improvement_iteration_mutations", mutated.size());
            metricsService.recordMetric("improvement_iteration_best_score", currentBest);

            logger.info("迭代完成: iteration={}, improved={}, bestScore={}, duration={}ms",
                    iteration, improved, currentBest, duration);

            return new ImprovementResult(iteration, improved, currentBest, selected.size(), "迭代完成");

        } catch (Exception e) {
            logger.error("迭代执行失败: iteration={}", iteration, e);
            return new ImprovementResult(iteration, false, lastBestScore, 0, "错误: " + e.getMessage());
        }
    }

    /**
     * 异步执行单次改进迭代
     *
     * @param agentId Agent ID
     * @param context 评估上下文
     * @return 包含改进结果的CompletableFuture
     */
    public CompletableFuture<ImprovementResult> executeIterationAsync(String agentId,
                                                                       Evaluator.EvaluationContext context) {
        return CompletableFuture.supplyAsync(() -> executeIteration(agentId, context));
    }

    /**
     * 执行完整改进循环
     *
     * 持续执行迭代直到达到收敛条件或最大迭代次数
     *
     * @param agentId Agent ID
     * @param context 评估上下文
     * @return 循环执行结果
     */
    public LoopExecutionResult executeLoop(String agentId, Evaluator.EvaluationContext context) {
        if (isRunning.get()) {
            logger.warn("改进循环已在运行中: agentId={}", agentId);
            return new LoopExecutionResult(0, 0, false, "循环已在运行");
        }

        if (!isRunning.compareAndSet(false, true)) {
            return new LoopExecutionResult(0, 0, false, "无法获取运行锁");
        }

        try {
            logger.info("开始执行改进循环: agentId={}, maxIterations={}", agentId, maxIterations);

            int improvements = 0;

            for (int i = 0; i < maxIterations; i++) {
                if (Thread.currentThread().isInterrupted()) {
                    logger.info("循环被中断: agentId={}, completedIterations={}", agentId, i);
                    break;
                }

                ImprovementResult result = executeIteration(agentId, context);

                if (result.isImproved()) {
                    improvements++;
                }

                if (convergenceCount >= 5) {
                    logger.info("检测到收敛，停止循环: agentId={}, iterations={}, convergenceCount={}",
                            agentId, i + 1, convergenceCount);
                    break;
                }

                metricsService.recordMetric("improvement_loop_iteration", i + 1);
                metricsService.recordMetric("improvement_loop_improvements", improvements);
            }

            boolean converged = convergenceCount >= 5;
            logger.info("改进循环完成: agentId={}, totalIterations={}, improvements={}, converged={}",
                    agentId, currentIteration.get(), improvements, converged);

            return new LoopExecutionResult(currentIteration.get(), improvements, converged,
                    converged ? "收敛" : "达到最大迭代次数");

        } finally {
            isRunning.set(false);
        }
    }

    /**
     * 选择表现最佳的组件
     */
    private List<AgentCodeComponent> selectTopPerformers(
            List<AgentCodeComponent> components,
            List<Evaluator.EvaluationResult> results,
            int count) {

        Map<String, Double> scoreMap = results.stream()
                .collect(Collectors.toMap(
                        Evaluator.EvaluationResult::getComponentId,
                        Evaluator.EvaluationResult::getOverallScore
                ));

        return components.stream()
                .sorted((c1, c2) -> {
                    Double s1 = scoreMap.getOrDefault(c1.getComponentId(), 0.0);
                    Double s2 = scoreMap.getOrDefault(c2.getComponentId(), 0.0);
                    return s2.compareTo(s1);
                })
                .limit(count)
                .collect(Collectors.toList());
    }

    /**
     * 检查是否收敛
     */
    public boolean isConverged() {
        return convergenceCount >= 5;
    }

    /**
     * 检查循环是否运行中
     */
    public boolean isRunning() {
        return isRunning.get();
    }

    /**
     * 获取当前迭代次数
     */
    public int getCurrentIteration() {
        return currentIteration.get();
    }

    /**
     * 获取上一次最佳分数
     */
    public double getLastBestScore() {
        return lastBestScore;
    }

    /**
     * 重置循环状态
     */
    public void reset() {
        currentIteration.set(0);
        lastBestScore = 0.0;
        convergenceCount = 0;
        isRunning.set(false);
        logger.info("SelfImprovementLoop状态已重置");
    }

    /**
     * 设置最大迭代次数
     */
    public void setMaxIterations(int maxIterations) {
        if (maxIterations > 0) {
            this.maxIterations = maxIterations;
            logger.info("最大迭代次数已更新: {}", maxIterations);
        }
    }

    /**
     * 获取最大迭代次数
     */
    public int getMaxIterations() {
        return maxIterations;
    }

    /**
     * 设置收敛阈值
     */
    public void setConvergenceThreshold(double threshold) {
        if (threshold >= 0.0 && threshold <= 1.0) {
            this.convergenceThreshold = threshold;
            logger.info("收敛阈值已更新: {}", threshold);
        }
    }

    /**
     * 获取收敛阈值
     */
    public double getConvergenceThreshold() {
        return convergenceThreshold;
    }

    /**
     * 停止循环
     */
    public void stop() {
        isRunning.set(false);
        logger.info("SelfImprovementLoop已请求停止");
    }

    /**
     * 改进结果封装
     */
    public static class ImprovementResult {
        private final int iteration;
        private final boolean improved;
        private final double bestScore;
        private final int selectedCount;
        private final String message;
        private final Instant timestamp;

        public ImprovementResult(int iteration, boolean improved, double bestScore,
                                 int selectedCount, String message) {
            this.iteration = iteration;
            this.improved = improved;
            this.bestScore = bestScore;
            this.selectedCount = selectedCount;
            this.message = message;
            this.timestamp = Instant.now();
        }

        public int getIteration() {
            return iteration;
        }

        public boolean isImproved() {
            return improved;
        }

        public double getBestScore() {
            return bestScore;
        }

        public int getSelectedCount() {
            return selectedCount;
        }

        public String getMessage() {
            return message;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        @Override
        public String toString() {
            return String.format("ImprovementResult[iteration=%d, improved=%s, bestScore=%.2f, selected=%d]",
                    iteration, improved, bestScore, selectedCount);
        }
    }

    /**
     * 循环执行结果封装
     */
    public static class LoopExecutionResult {
        private final int totalIterations;
        private final int improvements;
        private final boolean converged;
        private final String terminationReason;
        private final Instant completedAt;

        public LoopExecutionResult(int totalIterations, int improvements,
                                   boolean converged, String terminationReason) {
            this.totalIterations = totalIterations;
            this.improvements = improvements;
            this.converged = converged;
            this.terminationReason = terminationReason;
            this.completedAt = Instant.now();
        }

        public int getTotalIterations() {
            return totalIterations;
        }

        public int getImprovements() {
            return improvements;
        }

        public boolean isConverged() {
            return converged;
        }

        public String getTerminationReason() {
            return terminationReason;
        }

        public Instant getCompletedAt() {
            return completedAt;
        }

        public double getImprovementRate() {
            if (totalIterations == 0) {
                return 0.0;
            }
            return (double) improvements / totalIterations;
        }

        @Override
        public String toString() {
            return String.format("LoopExecutionResult[iterations=%d, improvements=%d, converged=%s, reason=%s]",
                    totalIterations, improvements, converged, terminationReason);
        }
    }
}
