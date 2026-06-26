package com.weiransoft.woagent.business.longtask.entity;

import com.weiransoft.woagent.business.longtask.enums.LongTaskStatus;
import jakarta.persistence.*;
import java.time.Instant;

/**
 * 长程任务实体
 * 表示一个需要多步骤执行的长程任务
 *
 * 功能说明：
 * 1. 长程任务生命周期管理 - 支持创建、执行、暂停、恢复、完成、取消等状态
 * 2. 检查点关联 - 关联当前检查点，支持断点恢复
 * 3. 任务清单关联 - 关联任务清单
 * 4. 交接历史记录 - 记录交接班历史
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@Entity
@Table(name = "long_tasks")
public class LongTask {

    /** 任务唯一标识 */
    @Id
    @Column(name = "id", nullable = false, unique = true, length = 64)
    private String taskId;

    /** 任务标题 */
    @Column(name = "title", nullable = false, length = 500)
    private String title;

    /** 任务描述 */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** 任务状态 */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private LongTaskStatus status;

    /** 关联的任务清单ID */
    @Column(name = "task_list_id", length = 64)
    private String taskListId;

    /** 当前检查点ID */
    @Column(name = "checkpoint_id", length = 64)
    private String checkpointId;

    /** 当前负责的Agent ID */
    @Column(name = "current_agent_id", length = 64)
    private String currentAgentId;

    /** 任务执行变量 - JSON格式存储 */
    @Column(name = "variables", columnDefinition = "TEXT")
    private String variablesJson;

    /** 任务执行结果 - JSON格式存储 */
    @Column(name = "results", columnDefinition = "TEXT")
    private String resultsJson;

    /** 交接历史 - JSON数组格式存储 */
    @Column(name = "handoff_history", columnDefinition = "TEXT")
    private String handoffHistoryJson;

    /** 创建时间 */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** 开始执行时间 */
    @Column(name = "started_at")
    private Instant startedAt;

    /** 完成时间 */
    @Column(name = "completed_at")
    private Instant completedAt;

    /** 预计剩余时间(分钟) */
    @Column(name = "estimated_remaining_minutes")
    private int estimatedRemainingMinutes;

    /** 创建者 */
    @Column(name = "creator_id", length = 64)
    private String creatorId;

    /** 最后修改者 */
    @Column(name = "last_modified_by", length = 64)
    private String lastModifiedBy;

    /** 错误信息 */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /** 完成步骤数 */
    @Column(name = "completed_steps_count")
    private int completedStepsCount;

    /** 总步骤数 */
    @Column(name = "total_steps_count")
    private int totalStepsCount;

    // ==================== 构造函数 ====================

    /**
     * 默认构造函数
     * JPA要求
     */
    public LongTask() {
        this.status = LongTaskStatus.PLANNING;
        this.createdAt = Instant.now();
        this.completedStepsCount = 0;
        this.totalStepsCount = 0;
        this.estimatedRemainingMinutes = 0;
    }

    /**
     * 基础构造函数
     *
     * @param taskId 任务ID
     * @param title 任务标题
     */
    public LongTask(String taskId, String title) {
        this();
        this.taskId = taskId;
        this.title = title;
    }

    // ==================== 业务方法 ====================

    /**
     * 开始执行任务
     */
    public void start() {
        if (this.status == LongTaskStatus.PLANNING || this.status == LongTaskStatus.PAUSED) {
            this.status = LongTaskStatus.RUNNING;
            if (this.startedAt == null) {
                this.startedAt = Instant.now();
            }
        }
    }

    /**
     * 暂停任务
     */
    public void pause() {
        if (this.status == LongTaskStatus.RUNNING) {
            this.status = LongTaskStatus.PAUSED;
        }
    }

    /**
     * 恢复任务
     */
    public void resume() {
        if (this.status == LongTaskStatus.PAUSED) {
            this.status = LongTaskStatus.RUNNING;
        }
    }

    /**
     * 标记任务为完成
     */
    public void complete() {
        this.status = LongTaskStatus.COMPLETED;
        this.completedAt = Instant.now();
    }

    /**
     * 标记任务为失败
     *
     * @param errorMessage 错误信息
     */
    public void fail(String errorMessage) {
        this.status = LongTaskStatus.FAILED;
        this.errorMessage = errorMessage;
        this.completedAt = Instant.now();
    }

    /**
     * 取消任务
     */
    public void cancel() {
        this.status = LongTaskStatus.CANCELLED;
        this.completedAt = Instant.now();
    }

    /**
     * 更新进度
     *
     * @param completedSteps 已完成步骤数
     * @param totalSteps 总步骤数
     */
    public void updateProgress(int completedSteps, int totalSteps) {
        this.completedStepsCount = completedSteps;
        this.totalStepsCount = totalSteps;
    }

    /**
     * 计算进度百分比
     *
     * @return 完成百分比 (0-100)
     */
    public double calculateProgress() {
        if (totalStepsCount <= 0) {
            return 0.0;
        }
        return ((double) completedStepsCount / totalStepsCount) * 100;
    }

    /**
     * 检查任务是否可恢复
     *
     * @return 如果可以恢复返回true
     */
    public boolean canResume() {
        return status == LongTaskStatus.PAUSED || status == LongTaskStatus.FAILED;
    }

    /**
     * 检查任务是否在执行中
     *
     * @return 如果正在执行返回true
     */
    public boolean isRunning() {
        return status == LongTaskStatus.RUNNING;
    }

    /**
     * 检查任务是否已完成
     *
     * @return 如果已完成返回true
     */
    public boolean isCompleted() {
        return status == LongTaskStatus.COMPLETED;
    }

    /**
     * 交接给新的Agent
     *
     * @param fromAgent 交出任务的Agent
     * @param toAgent 接收任务的Agent
     */
    public void handoff(String fromAgent, String toAgent) {
        this.currentAgentId = toAgent;
        // 交接历史应该通过专门的HandoffDocument管理，这里仅更新currentAgentId
    }

    /**
     * 设置当前检查点
     *
     * @param checkpointId 检查点ID
     */
    public void setCurrentCheckpoint(String checkpointId) {
        this.checkpointId = checkpointId;
    }

    /**
     * 设置当前Agent
     *
     * @param agentId Agent ID
     */
    public void setCurrentAgent(String agentId) {
        this.currentAgentId = agentId;
    }

    // ==================== Getters and Setters ====================

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public LongTaskStatus getStatus() {
        return status;
    }

    public void setStatus(LongTaskStatus status) {
        this.status = status;
    }

    public String getTaskListId() {
        return taskListId;
    }

    public void setTaskListId(String taskListId) {
        this.taskListId = taskListId;
    }

    public String getCheckpointId() {
        return checkpointId;
    }

    public void setCheckpointId(String checkpointId) {
        this.checkpointId = checkpointId;
    }

    public String getCurrentAgentId() {
        return currentAgentId;
    }

    public void setCurrentAgentId(String currentAgentId) {
        this.currentAgentId = currentAgentId;
    }

    public String getVariablesJson() {
        return variablesJson;
    }

    public void setVariablesJson(String variablesJson) {
        this.variablesJson = variablesJson;
    }

    public String getResultsJson() {
        return resultsJson;
    }

    public void setResultsJson(String resultsJson) {
        this.resultsJson = resultsJson;
    }

    public String getHandoffHistoryJson() {
        return handoffHistoryJson;
    }

    public void setHandoffHistoryJson(String handoffHistoryJson) {
        this.handoffHistoryJson = handoffHistoryJson;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public int getEstimatedRemainingMinutes() {
        return estimatedRemainingMinutes;
    }

    public void setEstimatedRemainingMinutes(int estimatedRemainingMinutes) {
        this.estimatedRemainingMinutes = estimatedRemainingMinutes;
    }

    public String getCreatorId() {
        return creatorId;
    }

    public void setCreatorId(String creatorId) {
        this.creatorId = creatorId;
    }

    public String getLastModifiedBy() {
        return lastModifiedBy;
    }

    public void setLastModifiedBy(String lastModifiedBy) {
        this.lastModifiedBy = lastModifiedBy;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public int getCompletedStepsCount() {
        return completedStepsCount;
    }

    public void setCompletedStepsCount(int completedStepsCount) {
        this.completedStepsCount = completedStepsCount;
    }

    public int getTotalStepsCount() {
        return totalStepsCount;
    }

    public void setTotalStepsCount(int totalStepsCount) {
        this.totalStepsCount = totalStepsCount;
    }

    /**
     * 生成任务摘要信息
     *
     * @return 摘要字符串
     */
    public String toSummary() {
        return String.format("LongTask[id=%s, title=%s, status=%s, agent=%s, progress=%.1f%%]",
                taskId, title, status, currentAgentId, calculateProgress());
    }
}