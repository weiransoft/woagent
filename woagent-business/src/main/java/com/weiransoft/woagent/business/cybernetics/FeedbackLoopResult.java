package com.weiransoft.woagent.business.cybernetics;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 反馈循环结果
 *
 * 记录反馈控制循环的最终执行结果，
 * 包含最终内容、评分、判定、迭代次数、使用的策略、反馈历史和退出原因。
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
public class FeedbackLoopResult {

    /** 任务ID */
    private String taskId;

    /** 最终改进后的内容 */
    private String finalContent;

    /** 最终评分（0-100） */
    private double finalScore;

    /** 最终判定 */
    private Verdict verdict;

    /** 实际迭代次数 */
    private int iterationCount;

    /** 最终使用的策略名称 */
    private String strategyUsed;

    /** 每次迭代的反馈记录 */
    private List<FeedbackRecord> feedbackHistory = new ArrayList<>();

    /** 退出原因描述 */
    private String exitReason;

    /** 总执行耗时（毫秒） */
    private long totalExecutionTimeMs;

    /** 结果生成时间 */
    private Instant completedAt;

    /**
     * 默认构造函数
     */
    public FeedbackLoopResult() {
        this.completedAt = Instant.now();
    }

    /**
     * 判断反馈循环是否成功达标
     *
     * @return 如果最终判定为 PASS 或 WARNING 返回 true
     */
    public boolean isQualityMet() {
        return verdict != null && verdict.isPassing();
    }

    /**
     * 获取最后一次迭代的反馈记录
     *
     * @return 最后一次反馈记录，如果没有记录返回 null
     */
    public FeedbackRecord getLastFeedback() {
        if (feedbackHistory == null || feedbackHistory.isEmpty()) {
            return null;
        }
        return feedbackHistory.get(feedbackHistory.size() - 1);
    }

    /**
     * 生成结果摘要
     *
     * @return 摘要字符串
     */
    public String toSummary() {
        return String.format(
                "FeedbackLoopResult[taskId=%s, score=%.1f, verdict=%s, iterations=%d, strategy=%s, exitReason=%s, time=%dms]",
                taskId, finalScore, verdict, iterationCount, strategyUsed, exitReason, totalExecutionTimeMs);
    }

    // ==================== Getters and Setters ====================

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getFinalContent() {
        return finalContent;
    }

    public void setFinalContent(String finalContent) {
        this.finalContent = finalContent;
    }

    public double getFinalScore() {
        return finalScore;
    }

    public void setFinalScore(double finalScore) {
        this.finalScore = finalScore;
    }

    public Verdict getVerdict() {
        return verdict;
    }

    public void setVerdict(Verdict verdict) {
        this.verdict = verdict;
    }

    public int getIterationCount() {
        return iterationCount;
    }

    public void setIterationCount(int iterationCount) {
        this.iterationCount = iterationCount;
    }

    public String getStrategyUsed() {
        return strategyUsed;
    }

    public void setStrategyUsed(String strategyUsed) {
        this.strategyUsed = strategyUsed;
    }

    public List<FeedbackRecord> getFeedbackHistory() {
        return feedbackHistory;
    }

    public void setFeedbackHistory(List<FeedbackRecord> feedbackHistory) {
        this.feedbackHistory = feedbackHistory != null ? new ArrayList<>(feedbackHistory) : new ArrayList<>();
    }

    public String getExitReason() {
        return exitReason;
    }

    public void setExitReason(String exitReason) {
        this.exitReason = exitReason;
    }

    public long getTotalExecutionTimeMs() {
        return totalExecutionTimeMs;
    }

    public void setTotalExecutionTimeMs(long totalExecutionTimeMs) {
        this.totalExecutionTimeMs = totalExecutionTimeMs;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }
}
