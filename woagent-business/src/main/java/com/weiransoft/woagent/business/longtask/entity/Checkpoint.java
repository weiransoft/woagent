package com.weiransoft.woagent.business.longtask.entity;

import com.weiransoft.woagent.business.longtask.enums.CheckpointStatus;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * 检查点实体
 * 记录任务在某个时间点的完整状态，支持断点恢复
 *
 * 功能说明：
 * 1. 检查点创建和保存 - 定期保存任务状态，支持从任意检查点恢复
 * 2. 数据完整性校验 - 使用Hash确保检查点数据未被篡改或损坏
 * 3. 过期清理 - 支持设置过期时间，自动清理过期检查点
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@Entity
@Table(name = "checkpoints")
public class Checkpoint {

    /** 检查点唯一标识 */
    @Id
    @Column(name = "id", nullable = false, unique = true, length = 64)
    private String checkpointId;

    /** 关联的任务ID */
    @Column(name = "task_id", nullable = false, length = 64)
    private String taskId;

    /** 当前步骤ID */
    @Column(name = "step_id", length = 64)
    private String stepId;

    /** 当前步骤名称 */
    @Column(name = "step_name", length = 255)
    private String stepName;

    /** 当前负责的Agent ID */
    @Column(name = "agent_id", length = 64)
    private String agentId;

    /** 检查点状态 */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private CheckpointStatus status;

    /** 已完成的步骤列表 - JSON数组格式存储 */
    @Column(name = "completed_steps", columnDefinition = "TEXT")
    private String completedStepsJson;

    /** 剩余步骤列表 - JSON数组格式存储 */
    @Column(name = "remaining_steps", columnDefinition = "TEXT")
    private String remainingStepsJson;

    /** 进度百分比 (0-100) */
    @Column(name = "progress_percentage")
    private double progressPercentage;

    /** 上下文快照 - JSON格式存储 */
    @Column(name = "context_snapshot", columnDefinition = "TEXT")
    private String contextSnapshotJson;

    /** 变量状态 - JSON格式存储 */
    @Column(name = "variables", columnDefinition = "TEXT")
    private String variablesJson;

    /** 输出结果 - JSON格式存储 */
    @Column(name = "outputs", columnDefinition = "TEXT")
    private String outputsJson;

    /** 创建时间 */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** 更新时间 */
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** 过期时间 - 超过此时间检查点将被清理 */
    @Column(name = "expires_at")
    private Instant expiresAt;

    /** 数据完整性校验Hash - 使用SHA-256计算 */
    @Column(name = "checkpoint_hash", length = 64)
    private String checkpointHash;

    /** 检查点保存原因 */
    @Column(name = "save_reason", length = 255)
    private String saveReason;

    // ==================== 构造函数 ====================

    /**
     * 默认构造函数
     * JPA要求
     */
    public Checkpoint() {
        this.status = CheckpointStatus.ACTIVE;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.progressPercentage = 0.0;
    }

    /**
     * 完整构造函数
     *
     * @param checkpointId 检查点ID
     * @param taskId 任务ID
     * @param agentId Agent ID
     */
    public Checkpoint(String checkpointId, String taskId, String agentId) {
        this();
        this.checkpointId = checkpointId;
        this.taskId = taskId;
        this.agentId = agentId;
    }

    // ==================== 业务方法 ====================

    /**
     * 更新检查点状态
     *
     * @param newStatus 新的状态
     */
    public void updateStatus(CheckpointStatus newStatus) {
        this.status = newStatus;
        this.updatedAt = Instant.now();
    }

    /**
     * 检查检查点是否已过期
     *
     * @return 如果已过期返回true
     */
    public boolean isExpired() {
        if (expiresAt == null) {
            return false;
        }
        return Instant.now().isAfter(expiresAt);
    }

    /**
     * 检查检查点数据是否有效
     *
     * @return 如果数据有效返回true
     */
    public boolean isValid() {
        return status != CheckpointStatus.EXPIRED && !isExpired();
    }

    /**
     * 标记检查点为已完成
     */
    public void markCompleted() {
        this.status = CheckpointStatus.COMPLETED;
        this.updatedAt = Instant.now();
    }

    /**
     * 标记检查点为失败
     */
    public void markFailed() {
        this.status = CheckpointStatus.FAILED;
        this.updatedAt = Instant.now();
    }

    /**
     * 标记检查点为过期
     */
    public void markExpired() {
        this.status = CheckpointStatus.EXPIRED;
        this.updatedAt = Instant.now();
    }

    /**
     * 更新进度百分比
     *
     * @param progress 新的进度值 (0-100)
     */
    public void updateProgress(double progress) {
        this.progressPercentage = Math.max(0, Math.min(100, progress));
        this.updatedAt = Instant.now();
    }

    // ==================== Getters and Setters ====================

    public String getCheckpointId() {
        return checkpointId;
    }

    public void setCheckpointId(String checkpointId) {
        this.checkpointId = checkpointId;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getStepId() {
        return stepId;
    }

    public void setStepId(String stepId) {
        this.stepId = stepId;
    }

    public String getStepName() {
        return stepName;
    }

    public void setStepName(String stepName) {
        this.stepName = stepName;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public CheckpointStatus getStatus() {
        return status;
    }

    public void setStatus(CheckpointStatus status) {
        this.status = status;
    }

    public String getCompletedStepsJson() {
        return completedStepsJson;
    }

    public void setCompletedStepsJson(String completedStepsJson) {
        this.completedStepsJson = completedStepsJson;
    }

    public String getRemainingStepsJson() {
        return remainingStepsJson;
    }

    public void setRemainingStepsJson(String remainingStepsJson) {
        this.remainingStepsJson = remainingStepsJson;
    }

    public double getProgressPercentage() {
        return progressPercentage;
    }

    public void setProgressPercentage(double progressPercentage) {
        this.progressPercentage = progressPercentage;
    }

    public String getContextSnapshotJson() {
        return contextSnapshotJson;
    }

    public void setContextSnapshotJson(String contextSnapshotJson) {
        this.contextSnapshotJson = contextSnapshotJson;
    }

    public String getVariablesJson() {
        return variablesJson;
    }

    public void setVariablesJson(String variablesJson) {
        this.variablesJson = variablesJson;
    }

    public String getOutputsJson() {
        return outputsJson;
    }

    public void setOutputsJson(String outputsJson) {
        this.outputsJson = outputsJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public String getCheckpointHash() {
        return checkpointHash;
    }

    public void setCheckpointHash(String checkpointHash) {
        this.checkpointHash = checkpointHash;
    }

    public String getSaveReason() {
        return saveReason;
    }

    public void setSaveReason(String saveReason) {
        this.saveReason = saveReason;
    }

    /**
     * 生成检查点摘要信息
     *
     * @return 摘要字符串
     */
    public String toSummary() {
        return String.format("Checkpoint[id=%s, taskId=%s, step=%s, progress=%.1f%%, status=%s]",
                checkpointId, taskId, stepName, progressPercentage, status);
    }
}