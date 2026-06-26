package com.weiransoft.woagent.business.observability.analysis.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 执行任务实体
 * 用于存储优化建议的执行任务信息
 */
@Entity
@Table(name = "analysis_execution_task")
public class ExecutionTaskEntity {
    
    /**
     * 执行任务 ID
     */
    @Id
    @Column(name = "execution_task_id", length = 64)
    private String executionTaskId;
    
    /**
     * 审批请求 ID
     */
    @Column(name = "approval_request_id", length = 64, nullable = false)
    private String approvalRequestId;
    
    /**
     * 执行人 ID
     */
    @Column(name = "executor_id", length = 64, nullable = false)
    private String executorId;
    
    /**
     * 执行状态：PENDING, RUNNING, COMPLETED, FAILED, CANCELLED
     */
    @Column(name = "status", length = 32, nullable = false)
    private String status;
    
    /**
     * 执行进度 (0-100)
     */
    @Column(name = "progress")
    private Integer progress;
    
    /**
     * 开始时间
     */
    @Column(name = "started_at")
    private Instant startedAt;
    
    /**
     * 完成时间
     */
    @Column(name = "completed_at")
    private Instant completedAt;
    
    /**
     * 执行结果消息
     */
    @Column(name = "result_message", columnDefinition = "TEXT")
    private String resultMessage;
    
    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    
    /**
     * 更新时间
     */
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    
    // Getters and Setters
    
    public String getExecutionTaskId() {
        return executionTaskId;
    }
    
    public void setExecutionTaskId(String executionTaskId) {
        this.executionTaskId = executionTaskId;
    }
    
    public String getApprovalRequestId() {
        return approvalRequestId;
    }
    
    public void setApprovalRequestId(String approvalRequestId) {
        this.approvalRequestId = approvalRequestId;
    }
    
    public String getExecutorId() {
        return executorId;
    }
    
    public void setExecutorId(String executorId) {
        this.executorId = executorId;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public Integer getProgress() {
        return progress;
    }
    
    public void setProgress(Integer progress) {
        this.progress = progress;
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
    
    public String getResultMessage() {
        return resultMessage;
    }
    
    public void setResultMessage(String resultMessage) {
        this.resultMessage = resultMessage;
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
}
