package com.weiransoft.woagent.business.cybernetics;

import java.time.Instant;

/**
 * 执行案例实体
 *
 * 记录一次完整的任务执行案例，用于案例检索和策略学习。
 * 案例库是反馈控制环的核心数据结构，支撑基于案例的策略选择机制。
 *
 * 字段说明：
 * - caseId: 案例唯一标识
 * - taskType: 任务类型（如 code_generation、code_review、refactoring 等）
 * - complexity: 任务复杂度评分（1-10），1最简单，10最复杂
 * - strategyName: 使用的执行策略名称（conservative/balanced/aggressive）
 * - success: 执行是否成功
 * - executionTimeMs: 执行耗时（毫秒）
 * - timestamp: 案例创建时间
 * - errorType: 错误类型（可选，仅在执行失败时填写）
 *
 * @author WoAgent
 * @version 1.0.0
 * @since 2026-05-25
 */
public class ExecutionCase {

    /** 案例唯一标识 */
    private String caseId;

    /** 任务类型 */
    private String taskType;

    /** 任务复杂度评分（1-10） */
    private int complexity;

    /** 使用的执行策略名称 */
    private String strategyName;

    /** 执行是否成功 */
    private boolean success;

    /** 执行耗时（毫秒） */
    private long executionTimeMs;

    /** 案例创建时间 */
    private Instant timestamp;

    /** 错误类型（可选，仅在执行失败时填写） */
    private String errorType;

    /**
     * 默认构造函数
     */
    public ExecutionCase() {
        this.timestamp = Instant.now();
    }

    /**
     * 完整构造函数
     *
     * @param caseId 案例唯一标识
     * @param taskType 任务类型
     * @param complexity 任务复杂度评分（1-10）
     * @param strategyName 使用的执行策略名称
     * @param success 执行是否成功
     * @param executionTimeMs 执行耗时（毫秒）
     * @param timestamp 案例创建时间
     * @param errorType 错误类型（可选）
     */
    public ExecutionCase(String caseId, String taskType, int complexity, String strategyName,
                         boolean success, long executionTimeMs, Instant timestamp, String errorType) {
        this.caseId = caseId;
        this.taskType = taskType;
        this.complexity = Math.max(1, Math.min(10, complexity));
        this.strategyName = strategyName;
        this.success = success;
        this.executionTimeMs = executionTimeMs;
        this.timestamp = timestamp != null ? timestamp : Instant.now();
        this.errorType = errorType;
    }

    /**
     * 判断该案例是否与指定任务类型和复杂度相似
     *
     * 相似条件：任务类型相同且复杂度差异不超过2
     *
     * @param otherTaskType 目标任务类型
     * @param otherComplexity 目标复杂度
     * @return 如果相似返回 true
     */
    public boolean isSimilarTo(String otherTaskType, int otherComplexity) {
        if (!this.taskType.equals(otherTaskType)) {
            return false;
        }
        return Math.abs(this.complexity - otherComplexity) <= 2;
    }

    /**
     * 生成案例摘要
     *
     * @return 摘要字符串
     */
    public String toSummary() {
        return String.format("ExecutionCase[id=%s, type=%s, complexity=%d, strategy=%s, success=%s, time=%dms]",
                caseId, taskType, complexity, strategyName, success, executionTimeMs);
    }

    // ==================== Getters and Setters ====================

    public String getCaseId() {
        return caseId;
    }

    public void setCaseId(String caseId) {
        this.caseId = caseId;
    }

    public String getTaskType() {
        return taskType;
    }

    public void setTaskType(String taskType) {
        this.taskType = taskType;
    }

    public int getComplexity() {
        return complexity;
    }

    public void setComplexity(int complexity) {
        this.complexity = Math.max(1, Math.min(10, complexity));
    }

    public String getStrategyName() {
        return strategyName;
    }

    public void setStrategyName(String strategyName) {
        this.strategyName = strategyName;
    }

    public boolean isSuccess() {
        return success;
    }

    public void setSuccess(boolean success) {
        this.success = success;
    }

    public long getExecutionTimeMs() {
        return executionTimeMs;
    }

    public void setExecutionTimeMs(long executionTimeMs) {
        this.executionTimeMs = executionTimeMs;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getErrorType() {
        return errorType;
    }

    public void setErrorType(String errorType) {
        this.errorType = errorType;
    }
}
