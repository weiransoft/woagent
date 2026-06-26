package com.weiransoft.woagent.business.cybernetics;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 评估报告
 *
 * 记录 EvaluatorService 对内容的评估结果，
 * 包含综合评分、判定、各维度评分、违规项和改进建议。
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public class EvaluationReport {

    /** 综合评分（0-100） */
    private double overallScore;

    /** 各维度评分 */
    private Map<String, Double> dimensionScores = new HashMap<>();

    /** Karpathy验证发现的违规项 */
    private List<ValidationViolation> violations = new ArrayList<>();

    /** 改进建议 */
    private List<String> suggestions = new ArrayList<>();

    /** 最终判定 */
    private Verdict verdict;

    /** 评估时间 */
    private Instant evaluatedAt;

    /** 评估耗时（毫秒） */
    private long executionTimeMs;

    /**
     * 默认构造函数
     */
    public EvaluationReport() {
    }

    /**
     * 全参数构造函数
     *
     * @param overallScore 综合评分
     * @param dimensionScores 各维度评分
     * @param violations 违规项列表
     * @param suggestions 改进建议
     * @param verdict 判定结果
     * @param evaluatedAt 评估时间
     */
    public EvaluationReport(double overallScore, Map<String, Double> dimensionScores,
                            List<ValidationViolation> violations, List<String> suggestions,
                            Verdict verdict, Instant evaluatedAt) {
        this.overallScore = overallScore;
        this.dimensionScores = dimensionScores != null ? new HashMap<>(dimensionScores) : new HashMap<>();
        this.violations = violations != null ? new ArrayList<>(violations) : new ArrayList<>();
        this.suggestions = suggestions != null ? new ArrayList<>(suggestions) : new ArrayList<>();
        this.verdict = verdict;
        this.evaluatedAt = evaluatedAt;
    }

    /**
     * 判断评估是否通过
     *
     * @return 如果判定为 APPROVED 返回 true
     */
    public boolean isPassing() {
        return verdict != null && verdict.isPassing();
    }

    /**
     * 获取严重违规数量（CRITICAL 或 HIGH 级别）
     *
     * @return 严重违规数量
     */
    public long getCriticalViolationCount() {
        return violations.stream()
                .filter(v -> v.getSeverity() == Severity.CRITICAL || v.getSeverity() == Severity.HIGH)
                .count();
    }

    /**
     * 生成报告摘要
     *
     * @return 摘要字符串
     */
    public String toSummary() {
        return String.format("EvaluationReport[score=%.1f, verdict=%s, violations=%d, suggestions=%d]",
                overallScore, verdict, violations.size(), suggestions.size());
    }

    // ==================== Getters and Setters ====================

    public double getOverallScore() {
        return overallScore;
    }

    public void setOverallScore(double overallScore) {
        this.overallScore = overallScore;
    }

    public Map<String, Double> getDimensionScores() {
        return dimensionScores;
    }

    public void setDimensionScores(Map<String, Double> dimensionScores) {
        this.dimensionScores = dimensionScores != null ? new HashMap<>(dimensionScores) : new HashMap<>();
    }

    public List<ValidationViolation> getViolations() {
        return violations;
    }

    public void setViolations(List<ValidationViolation> violations) {
        this.violations = violations != null ? new ArrayList<>(violations) : new ArrayList<>();
    }

    public List<String> getSuggestions() {
        return suggestions;
    }

    public void setSuggestions(List<String> suggestions) {
        this.suggestions = suggestions != null ? new ArrayList<>(suggestions) : new ArrayList<>();
    }

    public Verdict getVerdict() {
        return verdict;
    }

    public void setVerdict(Verdict verdict) {
        this.verdict = verdict;
    }

    public Instant getEvaluatedAt() {
        return evaluatedAt;
    }

    public void setEvaluatedAt(Instant evaluatedAt) {
        this.evaluatedAt = evaluatedAt;
    }

    public long getExecutionTimeMs() {
        return executionTimeMs;
    }

    public void setExecutionTimeMs(long executionTimeMs) {
        this.executionTimeMs = executionTimeMs;
    }
}
