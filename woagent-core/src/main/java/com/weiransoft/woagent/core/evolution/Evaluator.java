package com.weiransoft.woagent.core.evolution;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * 评估器组件
 *
 * 负责评估变异后组件的性能。
 * 支持多维度评估：性能、效率、稳定性等。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Component
public class Evaluator {

    private static final Logger logger = LoggerFactory.getLogger(Evaluator.class);

    /**
     * 默认性能权重
     */
    private static final double DEFAULT_PERFORMANCE_WEIGHT = 0.4;

    /**
     * 默认效率权重
     */
    private static final double DEFAULT_EFFICIENCY_WEIGHT = 0.3;

    /**
     * 默认稳定性权重
     */
    private static final double DEFAULT_STABILITY_WEIGHT = 0.3;

    /**
     * 性能权重
     */
    private double performanceWeight;

    /**
     * 效率权重
     */
    private double efficiencyWeight;

    /**
     * 稳定性权重
     */
    private double stabilityWeight;

    /**
     * 评估历史
     */
    private final List<EvaluationRecord> evaluationHistory;

    /**
     * 构造函数
     */
    public Evaluator() {
        this(DEFAULT_PERFORMANCE_WEIGHT, DEFAULT_EFFICIENCY_WEIGHT, DEFAULT_STABILITY_WEIGHT);
    }

    /**
     * 构造函数
     *
     * @param performanceWeight 性能权重
     * @param efficiencyWeight 效率权重
     * @param stabilityWeight 稳定性权重
     */
    public Evaluator(double performanceWeight, double efficiencyWeight, double stabilityWeight) {
        this.performanceWeight = performanceWeight;
        this.efficiencyWeight = efficiencyWeight;
        this.stabilityWeight = stabilityWeight;
        this.evaluationHistory = new ArrayList<>();
        normalizeWeights();
        logger.info("Evaluator初始化完成，性能权重: {}, 效率权重: {}, 稳定性权重: {}",
                performanceWeight, efficiencyWeight, stabilityWeight);
    }

    /**
     * 评估组件
     *
     * @param component 待评估组件
     * @param context 评估上下文
     * @return 评估结果
     */
    public EvaluationResult evaluate(AgentCodeComponent component, EvaluationContext context) {
        if (component == null) {
            throw new IllegalArgumentException("组件不能为空");
        }

        long startTime = System.currentTimeMillis();

        double performanceScore = evaluatePerformance(component, context);
        double efficiencyScore = evaluateEfficiency(component, context);
        double stabilityScore = evaluateStability(component, context);

        double overallScore = calculateOverallScore(performanceScore, efficiencyScore, stabilityScore);

        long duration = System.currentTimeMillis() - startTime;

        EvaluationResult result = new EvaluationResult(
                component.getComponentId(),
                overallScore,
                performanceScore,
                efficiencyScore,
                stabilityScore,
                duration
        );

        recordEvaluation(component, result, context);

        logger.debug("组件评估完成: id={}, score={}, duration={}ms",
                component.getComponentId(), overallScore, duration);

        return result;
    }

    /**
     * 批量评估
     *
     * @param components 组件列表
     * @param context 评估上下文
     * @return 评估结果列表
     */
    public List<EvaluationResult> evaluateBatch(List<AgentCodeComponent> components, EvaluationContext context) {
        if (components == null || components.isEmpty()) {
            return Collections.emptyList();
        }

        List<EvaluationResult> results = new ArrayList<>();
        for (AgentCodeComponent component : components) {
            results.add(evaluate(component, context));
        }

        logger.info("批量评估完成: 数量={}", components.size());
        return results;
    }

    /**
     * 评估性能
     */
    private double evaluatePerformance(AgentCodeComponent component, EvaluationContext context) {
        double score = 50.0;

        if (component.getContent() == null || component.getContent().isEmpty()) {
            return 0.0;
        }

        int contentLength = component.getContent().length();

        switch (component.getComponentType()) {
            case PROMPT:
                score += Math.min(20, contentLength / 50);
                if (component.getContent().contains("step") ||
                    component.getContent().contains("Step")) {
                    score += 10;
                }
                if (component.getContent().contains("example") ||
                    component.getContent().contains("Example")) {
                    score += 10;
                }
                break;

            case TOOL:
                score += Math.min(15, contentLength / 100);
                if (component.getContent().contains("execute") ||
                    component.getContent().contains("run")) {
                    score += 15;
                }
                break;

            case STRATEGY:
                score += Math.min(25, contentLength / 30);
                if (component.getContent().contains("recursive") ||
                    component.getContent().contains("adaptive")) {
                    score += 10;
                }
                break;

            case WORKFLOW:
                score += Math.min(20, contentLength / 40);
                long stepCount = component.getContent().lines().count();
                score += Math.min(15, stepCount * 3);
                break;
        }

        if (context != null && context.getHistoricalScore() != null) {
            double historicalBonus = (context.getHistoricalScore() - 50.0) * 0.2;
            score += historicalBonus;
        }

        return Math.max(0.0, Math.min(100.0, score));
    }

    /**
     * 评估效率
     */
    private double evaluateEfficiency(AgentCodeComponent component, EvaluationContext context) {
        double score = 50.0;

        if (component.getContent() == null || component.getContent().isEmpty()) {
            return 0.0;
        }

        int contentLength = component.getContent().length();

        if (contentLength < 100) {
            score += 15;
        } else if (contentLength < 500) {
            score += 10;
        } else if (contentLength < 1000) {
            score += 5;
        } else {
            score -= 5;
        }

        String content = component.getContent().toLowerCase();
        if (content.contains("optimize") || content.contains("efficient")) {
            score += 10;
        }
        if (content.contains("cache") || content.contains("buffer")) {
            score += 8;
        }
        if (content.contains("parallel") || content.contains("async")) {
            score += 10;
        }

        if (context != null && context.getExecutionTimeMs() != null) {
            long execTime = context.getExecutionTimeMs();
            if (execTime < 1000) {
                score += 20;
            } else if (execTime < 5000) {
                score += 10;
            } else if (execTime < 10000) {
                score += 5;
            } else {
                score -= 10;
            }
        }

        return Math.max(0.0, Math.min(100.0, score));
    }

    /**
     * 评估稳定性
     */
    private double evaluateStability(AgentCodeComponent component, EvaluationContext context) {
        double score = 50.0;

        if (component.getContent() == null || component.getContent().isEmpty()) {
            return 0.0;
        }

        String content = component.getContent();

        if (content.contains("error") || content.contains("exception") ||
            content.contains("catch") || content.contains("fallback")) {
            score += 15;
        }

        if (content.contains("validate") || content.contains("check")) {
            score += 10;
        }

        if (content.contains("retry") || content.contains("attempt")) {
            score += 8;
        }

        if (context != null && context.getErrorRate() != null) {
            double errorRate = context.getErrorRate();
            if (errorRate < 0.01) {
                score += 20;
            } else if (errorRate < 0.05) {
                score += 10;
            } else if (errorRate < 0.1) {
                score += 5;
            } else {
                score -= 15;
            }
        }

        if (context != null && context.getSuccessCount() != null && context.getTotalCount() != null) {
            double successRate = (double) context.getSuccessCount() / context.getTotalCount();
            score = score * 0.5 + successRate * 50;
        }

        return Math.max(0.0, Math.min(100.0, score));
    }

    /**
     * 计算综合评分
     */
    private double calculateOverallScore(double performance, double efficiency, double stability) {
        return performance * performanceWeight +
               efficiency * efficiencyWeight +
               stability * stabilityWeight;
    }

    /**
     * 记录评估历史
     */
    private void recordEvaluation(AgentCodeComponent component, EvaluationResult result, EvaluationContext context) {
        EvaluationRecord record = new EvaluationRecord(
                component.getComponentId(),
                component.getComponentType(),
                result.getOverallScore(),
                new Date(),
                context != null ? context.getTaskId() : null
        );
        evaluationHistory.add(record);

        if (evaluationHistory.size() > 1000) {
            evaluationHistory.remove(0);
        }
    }

    /**
     * 规范化权重
     */
    private void normalizeWeights() {
        double total = performanceWeight + efficiencyWeight + stabilityWeight;
        if (total > 0) {
            performanceWeight /= total;
            efficiencyWeight /= total;
            stabilityWeight /= total;
        } else {
            performanceWeight = DEFAULT_PERFORMANCE_WEIGHT;
            efficiencyWeight = DEFAULT_EFFICIENCY_WEIGHT;
            stabilityWeight = DEFAULT_STABILITY_WEIGHT;
        }
    }

    /**
     * 获取评估历史
     */
    public List<EvaluationRecord> getEvaluationHistory() {
        return new ArrayList<>(evaluationHistory);
    }

    /**
     * 获取评估历史统计
     */
    public Map<String, Object> getHistoryStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalEvaluations", evaluationHistory.size());

        if (evaluationHistory.isEmpty()) {
            stats.put("averageScore", 0.0);
            stats.put("maxScore", 0.0);
            stats.put("minScore", 0.0);
            return stats;
        }

        double sum = evaluationHistory.stream()
                .mapToDouble(EvaluationRecord::getScore)
                .sum();
        double avg = sum / evaluationHistory.size();

        double max = evaluationHistory.stream()
                .mapToDouble(EvaluationRecord::getScore)
                .max()
                .orElse(0.0);

        double min = evaluationHistory.stream()
                .mapToDouble(EvaluationRecord::getScore)
                .min()
                .orElse(0.0);

        stats.put("averageScore", avg);
        stats.put("maxScore", max);
        stats.put("minScore", min);

        return stats;
    }

    /**
     * 设置权重
     */
    public void setWeights(double performance, double efficiency, double stability) {
        this.performanceWeight = performance;
        this.efficiencyWeight = efficiency;
        this.stabilityWeight = stability;
        normalizeWeights();
    }

    /**
     * 评估结果
     */
    public static class EvaluationResult {
        private final String componentId;
        private final double overallScore;
        private final double performanceScore;
        private final double efficiencyScore;
        private final double stabilityScore;
        private final long evaluationTimeMs;

        public EvaluationResult(String componentId, double overallScore,
                              double performanceScore, double efficiencyScore,
                              double stabilityScore, long evaluationTimeMs) {
            this.componentId = componentId;
            this.overallScore = overallScore;
            this.performanceScore = performanceScore;
            this.efficiencyScore = efficiencyScore;
            this.stabilityScore = stabilityScore;
            this.evaluationTimeMs = evaluationTimeMs;
        }

        public String getComponentId() {
            return componentId;
        }

        public double getOverallScore() {
            return overallScore;
        }

        public double getPerformanceScore() {
            return performanceScore;
        }

        public double getEfficiencyScore() {
            return efficiencyScore;
        }

        public double getStabilityScore() {
            return stabilityScore;
        }

        public long getEvaluationTimeMs() {
            return evaluationTimeMs;
        }

        public String toSummary() {
            return String.format("Evaluation[component=%s, overall=%.2f, performance=%.2f, efficiency=%.2f, stability=%.2f]",
                    componentId, overallScore, performanceScore, efficiencyScore, stabilityScore);
        }
    }

    /**
     * 评估上下文
     */
    public static class EvaluationContext {
        private final String taskId;
        private final String agentId;
        private final Double historicalScore;
        private final Long executionTimeMs;
        private final Double errorRate;
        private final Integer successCount;
        private final Integer totalCount;

        private EvaluationContext(Builder builder) {
            this.taskId = builder.taskId;
            this.agentId = builder.agentId;
            this.historicalScore = builder.historicalScore;
            this.executionTimeMs = builder.executionTimeMs;
            this.errorRate = builder.errorRate;
            this.successCount = builder.successCount;
            this.totalCount = builder.totalCount;
        }

        public String getTaskId() {
            return taskId;
        }

        public String getAgentId() {
            return agentId;
        }

        public Double getHistoricalScore() {
            return historicalScore;
        }

        public Long getExecutionTimeMs() {
            return executionTimeMs;
        }

        public Double getErrorRate() {
            return errorRate;
        }

        public Integer getSuccessCount() {
            return successCount;
        }

        public Integer getTotalCount() {
            return totalCount;
        }

        public static Builder builder() {
            return new Builder();
        }

        public static class Builder {
            private String taskId;
            private String agentId;
            private Double historicalScore;
            private Long executionTimeMs;
            private Double errorRate;
            private Integer successCount;
            private Integer totalCount;

            public Builder taskId(String taskId) {
                this.taskId = taskId;
                return this;
            }

            public Builder agentId(String agentId) {
                this.agentId = agentId;
                return this;
            }

            public Builder historicalScore(Double historicalScore) {
                this.historicalScore = historicalScore;
                return this;
            }

            public Builder executionTimeMs(Long executionTimeMs) {
                this.executionTimeMs = executionTimeMs;
                return this;
            }

            public Builder errorRate(Double errorRate) {
                this.errorRate = errorRate;
                return this;
            }

            public Builder successCount(Integer successCount) {
                this.successCount = successCount;
                return this;
            }

            public Builder totalCount(Integer totalCount) {
                this.totalCount = totalCount;
                return this;
            }

            public EvaluationContext build() {
                return new EvaluationContext(this);
            }
        }
    }

    /**
     * 评估记录
     */
    public static class EvaluationRecord {
        private final String componentId;
        private final AgentCodeComponent.ComponentType componentType;
        private final double score;
        private final Date timestamp;
        private final String taskId;

        public EvaluationRecord(String componentId, AgentCodeComponent.ComponentType componentType,
                             double score, Date timestamp, String taskId) {
            this.componentId = componentId;
            this.componentType = componentType;
            this.score = score;
            this.timestamp = timestamp;
            this.taskId = taskId;
        }

        public String getComponentId() {
            return componentId;
        }

        public AgentCodeComponent.ComponentType getComponentType() {
            return componentType;
        }

        public double getScore() {
            return score;
        }

        public Date getTimestamp() {
            return timestamp;
        }

        public String getTaskId() {
            return taskId;
        }
    }
}
