package com.weiransoft.woagent.business.cybernetics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 控制论编排结果实体
 *
 * 记录三环控制编排器的完整执行结果，包含执行路径、复杂度评分、
 * 使用的策略、最终评分、判定结果、迭代次数、反馈历史、检查点标识、
 * 退出原因和总执行耗时。
 *
 * 执行路径说明：
 * - fast: 快速模式（复杂度≤3），直接执行 + 基础Guard验证
 * - standard: 标准模式（复杂度>3），Guard预验证 → 反馈闭环 → 检查点保存
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public class CyberneticsResult {

    /** 任务唯一标识 */
    private String taskId;

    /** 执行是否成功 */
    private boolean success;

    /** 执行路径（"fast" 或 "standard"） */
    private String executionPath;

    /** 任务复杂度评分（1-10） */
    private int complexity;

    /** 使用的策略名称 */
    private String strategyUsed;

    /** 最终评分（0-100） */
    private double finalScore;

    /** 最终判定结果 */
    private Verdict verdict;

    /** 实际迭代次数 */
    private int iterationCount;

    /** 每次迭代的反馈记录 */
    private List<FeedbackRecord> feedbackHistory = new ArrayList<>();

    /** 检查点标识（可选，标准模式下保存的检查点ID） */
    private String checkpointId;

    /** 退出原因描述 */
    private String exitReason;

    /** 总执行耗时（毫秒） */
    private long totalExecutionTimeMs;

    /** 动态选择的模型名称（如 deepseek-v4-flash 或 deepseek-v4-pro） */
    private String selectedModel;

    /**
     * 默认构造函数
     */
    public CyberneticsResult() {
    }

    /**
     * 创建失败结果
     *
     * @param taskId    任务ID
     * @param exitReason 失败原因
     * @return 失败的编排结果
     */
    public static CyberneticsResult failure(String taskId, String exitReason) {
        CyberneticsResult result = new CyberneticsResult();
        result.setTaskId(taskId);
        result.setSuccess(false);
        result.setVerdict(Verdict.REJECTED);
        result.setExitReason(exitReason);
        result.setFinalScore(0.0);
        return result;
    }

    /**
     * 判断编排是否成功且质量达标
     *
     * @return 如果成功且判定为通过返回 true
     */
    public boolean isQualityMet() {
        return success && verdict != null && verdict.isPassing();
    }

    /**
     * 判断是否为快速执行路径
     *
     * @return 如果执行路径为 fast 返回 true
     */
    public boolean isFastPath() {
        return "fast".equals(executionPath);
    }

    /**
     * 判断是否为标准执行路径
     *
     * @return 如果执行路径为 standard 返回 true
     */
    public boolean isStandardPath() {
        return "standard".equals(executionPath);
    }

    /**
     * 生成结果摘要
     *
     * @return 摘要字符串
     */
    public String toSummary() {
        return String.format(
                "CyberneticsResult[taskId=%s, success=%s, path=%s, complexity=%d, strategy=%s, "
                        + "score=%.1f, verdict=%s, iterations=%d, exitReason=%s, time=%dms]",
                taskId, success, executionPath, complexity, strategyUsed,
                finalScore, verdict, iterationCount, exitReason, totalExecutionTimeMs);
    }

    // ==================== Getters and Setters ====================

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public String getExecutionPath() {
        return executionPath;
    }

    public void setExecutionPath(String executionPath) {
        this.executionPath = executionPath;
    }

    public int getComplexity() {
        return complexity;
    }

    public void setComplexity(int complexity) {
        this.complexity = complexity;
    }

    public String getStrategyUsed() {
        return strategyUsed;
    }

    public void setStrategyUsed(String strategyUsed) {
        this.strategyUsed = strategyUsed;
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

    public List<FeedbackRecord> getFeedbackHistory() {
        return Collections.unmodifiableList(feedbackHistory);
    }

    public void setFeedbackHistory(List<FeedbackRecord> feedbackHistory) {
        this.feedbackHistory = feedbackHistory != null ? new ArrayList<>(feedbackHistory) : new ArrayList<>();
    }

    /**
     * 添加单条反馈记录
     *
     * @param record 反馈记录
     */
    public void addFeedbackRecord(FeedbackRecord record) {
        if (record != null) {
            this.feedbackHistory.add(record);
        }
    }

    public String getCheckpointId() {
        return checkpointId;
    }

    public void setCheckpointId(String checkpointId) {
        this.checkpointId = checkpointId;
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

    public String getSelectedModel() {
        return selectedModel;
    }

    public void setSelectedModel(String selectedModel) {
        this.selectedModel = selectedModel;
    }

    @Override
    public String toString() {
        return "CyberneticsResult{" +
                "taskId='" + taskId + '\'' +
                ", success=" + success +
                ", executionPath='" + executionPath + '\'' +
                ", complexity=" + complexity +
                ", strategyUsed='" + strategyUsed + '\'' +
                ", finalScore=" + finalScore +
                ", verdict=" + verdict +
                ", iterationCount=" + iterationCount +
                ", feedbackHistorySize=" + feedbackHistory.size() +
                ", checkpointId='" + checkpointId + '\'' +
                ", exitReason='" + exitReason + '\'' +
                ", totalExecutionTimeMs=" + totalExecutionTimeMs +
                '}';
    }
}
