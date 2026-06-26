package com.weiransoft.woagent.business.cybernetics;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 单次反馈记录
 *
 * 记录反馈控制环中单次迭代的评估结果，
 * 包含迭代序号、评分、判定、使用的策略、违规项和改进建议。
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
public class FeedbackRecord {

    /** 迭代序号（从1开始） */
    private int iteration;

    /** 本次迭代的评分（0-100） */
    private double score;

    /** 本次迭代的判定结果 */
    private Verdict verdict;

    /** 本次迭代使用的策略名称 */
    private String strategy;

    /** 本次迭代发现的违规项 */
    private List<ValidationViolation> violations = new ArrayList<>();

    /** 本次迭代的改进建议 */
    private List<String> suggestions = new ArrayList<>();

    /** 记录时间 */
    private Instant timestamp;

    /**
     * 默认构造函数
     */
    public FeedbackRecord() {
        this.timestamp = Instant.now();
    }

    /**
     * 完整构造函数
     *
     * @param iteration 迭代序号
     * @param score 评分
     * @param verdict 判定结果
     * @param strategy 使用的策略名称
     * @param violations 违规项列表
     * @param suggestions 改进建议列表
     * @param timestamp 记录时间
     */
    public FeedbackRecord(int iteration, double score, Verdict verdict, String strategy,
                          List<ValidationViolation> violations, List<String> suggestions,
                          Instant timestamp) {
        this.iteration = iteration;
        this.score = score;
        this.verdict = verdict;
        this.strategy = strategy;
        this.violations = violations != null ? new ArrayList<>(violations) : new ArrayList<>();
        this.suggestions = suggestions != null ? new ArrayList<>(suggestions) : new ArrayList<>();
        this.timestamp = timestamp != null ? timestamp : Instant.now();
    }

    /**
     * 判断本次迭代是否通过
     *
     * @return 如果判定为 PASS 或 WARNING 返回 true
     */
    public boolean isPassing() {
        return verdict != null && verdict.isPassing();
    }

    /**
     * 生成记录摘要
     *
     * @return 摘要字符串
     */
    public String toSummary() {
        return String.format("FeedbackRecord[iter=%d, score=%.1f, verdict=%s, strategy=%s, violations=%d]",
                iteration, score, verdict, strategy, violations.size());
    }

    // ==================== Getters and Setters ====================

    public int getIteration() {
        return iteration;
    }

    public void setIteration(int iteration) {
        this.iteration = iteration;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }

    public Verdict getVerdict() {
        return verdict;
    }

    public void setVerdict(Verdict verdict) {
        this.verdict = verdict;
    }

    public String getStrategy() {
        return strategy;
    }

    public void setStrategy(String strategy) {
        this.strategy = strategy;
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

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }
}
