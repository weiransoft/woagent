package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 工作流实体
 * 存储工作流定义和执行状态
 * 
 * 工作流用于：
 * - 定义多阶段智能体协作流程
 * - 管理阶段依赖关系
 * - 追踪交付物
 * - 支持审批流程
 */
@Entity
@Table(name = "workflows", indexes = {
    @Index(name = "idx_workflows_status", columnList = "status"),
    @Index(name = "idx_workflows_workspace", columnList = "workspace_id"),
    @Index(name = "idx_workflows_created", columnList = "created_at"),
    @Index(name = "idx_workflows_created_by", columnList = "created_by")
})
public class WorkflowEntity {

    /**
     * 工作流 ID（主键）
     */
    @Id
    @Column(name = "workflow_id", length = 36)
    private String workflowId;

    /**
     * 工作流名称
     */
    @Column(name = "name", length = 200, nullable = false)
    private String name;

    /**
     * 工作流描述
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * 工作流状态
     * PENDING, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "PENDING";

    /**
     * 阶段列表（JSON 格式）
     * 包含阶段定义、任务、交付物、审批流程
     */
    @Column(name = "phases", columnDefinition = "TEXT")
    private String phases;

    /**
     * 当前阶段索引
     */
    @Column(name = "current_phase_index")
    private Integer currentPhaseIndex = -1;

    /**
     * 当前阶段 ID
     */
    @Column(name = "current_phase_id", length = 36)
    private String currentPhaseId;

    /**
     * 工作空间 ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 创建者 ID
     */
    @Column(name = "created_by", length = 36)
    private String createdBy;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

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
     * 更新时间
     */
    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * 元数据（JSON 格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    /**
     * 进度百分比
     */
    @Column(name = "progress")
    private Double progress = 0.0;

    /**
     * 错误信息
     */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /**
     * 取消原因
     */
    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    /**
     * 标签（JSON 数组）
     */
    @Column(name = "tags", columnDefinition = "TEXT")
    private String tags;

    /**
     * 优先级
     */
    @Column(name = "priority")
    private Integer priority = 0;

    /**
     * 超时时间（毫秒）
     */
    @Column(name = "timeout_ms")
    private Long timeoutMs;

    /**
     * 工作流提示词
     */
    @Column(name = "prompt", columnDefinition = "TEXT")
    private String prompt;

    /**
     * 默认构造方法
     */
    public WorkflowEntity() {
        this.status = "PENDING";
        this.currentPhaseIndex = -1;
        this.progress = 0.0;
        this.priority = 0;
    }

    /**
     * 创建 WorkflowEntity 实例
     * 
     * @param workflowId 工作流 ID
     * @param name 名称
     * @param description 描述
     * @return WorkflowEntity 实例
     */
    public static WorkflowEntity create(String workflowId, String name, String description) {
        WorkflowEntity entity = new WorkflowEntity();
        entity.setWorkflowId(workflowId);
        entity.setName(name);
        entity.setDescription(description);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        return entity;
    }

    /**
     * 启动工作流
     */
    public void start() {
        this.status = "RUNNING";
        this.startedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 暂停工作流
     */
    public void pause() {
        this.status = "PAUSED";
        this.updatedAt = Instant.now();
    }

    /**
     * 恢复工作流
     */
    public void resume() {
        this.status = "RUNNING";
        this.updatedAt = Instant.now();
    }

    /**
     * 完成工作流
     */
    public void complete() {
        this.status = "COMPLETED";
        this.completedAt = Instant.now();
        this.progress = 100.0;
        this.updatedAt = Instant.now();
    }

    /**
     * 标记失败
     * 
     * @param error 错误信息
     */
    public void fail(String error) {
        this.status = "FAILED";
        this.errorMessage = error;
        this.completedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 取消工作流
     * 
     * @param reason 取消原因
     */
    public void cancel(String reason) {
        this.status = "CANCELLED";
        this.cancelReason = reason;
        this.completedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 检查是否为终态
     * 
     * @return 是否为终态
     */
    public boolean isTerminal() {
        return "COMPLETED".equals(status) || "FAILED".equals(status) || "CANCELLED".equals(status);
    }

    @PrePersist
    protected void onPersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    // Getters and Setters

    public String getWorkflowId() {
        return workflowId;
    }

    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPhases() {
        return phases;
    }

    public void setPhases(String phases) {
        this.phases = phases;
    }

    public Integer getCurrentPhaseIndex() {
        return currentPhaseIndex;
    }

    public void setCurrentPhaseIndex(Integer currentPhaseIndex) {
        this.currentPhaseIndex = currentPhaseIndex;
    }

    public String getCurrentPhaseId() {
        return currentPhaseId;
    }

    public void setCurrentPhaseId(String currentPhaseId) {
        this.currentPhaseId = currentPhaseId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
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

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    public Double getProgress() {
        return progress;
    }

    public void setProgress(Double progress) {
        this.progress = progress;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getCancelReason() {
        return cancelReason;
    }

    public void setCancelReason(String cancelReason) {
        this.cancelReason = cancelReason;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public Long getTimeoutMs() {
        return timeoutMs;
    }

    public void setTimeoutMs(Long timeoutMs) {
        this.timeoutMs = timeoutMs;
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }
}
