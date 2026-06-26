package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 资源更新任务实体
 * 存储资源更新任务信息
 */
@Entity
@Table(name = "resource_update_tasks", indexes = {
    @Index(name = "idx_task_resource", columnList = "resource_type, resource_id"),
    @Index(name = "idx_task_submitter", columnList = "submitter_id"),
    @Index(name = "idx_task_status", columnList = "status"),
    @Index(name = "idx_task_priority", columnList = "priority"),
    @Index(name = "idx_task_created", columnList = "created_at")
})
public class ResourceUpdateTaskEntity {

    /**
     * 任务ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 资源类型（KNOWLEDGE, EXPERIENCE, RULE, MEMORY）
     */
    @Column(name = "resource_type", length = 20, nullable = false)
    private String resourceType;

    /**
     * 资源ID
     */
    @Column(name = "resource_id", length = 36, nullable = false)
    private String resourceId;

    /**
     * 操作类型（CREATE, UPDATE, DELETE, MERGE）
     */
    @Column(name = "operation_type", length = 20, nullable = false)
    private String operationType;

    /**
     * 提交者ID（智能体ID）
     */
    @Column(name = "submitter_id", length = 36, nullable = false)
    private String submitterId;

    /**
     * 提交者名称
     */
    @Column(name = "submitter_name", length = 200)
    private String submitterName;

    /**
     * 资源数据（JSON格式）
     */
    @Column(name = "resource_data", columnDefinition = "TEXT")
    private String resourceData;

    /**
     * 变更说明
     */
    @Column(name = "change_description", columnDefinition = "TEXT")
    private String changeDescription;

    /**
     * 优先级（1-10，10最高）
     */
    @Column(name = "priority", nullable = false)
    private Integer priority = 5;

    /**
     * 任务状态（PENDING, APPROVED, REJECTED, MERGED, CONFLICT）
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "PENDING";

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

    /**
     * 审批者ID
     */
    @Column(name = "approver_id", length = 36)
    private String approverId;

    /**
     * 审批意见
     */
    @Column(name = "approval_comment", columnDefinition = "TEXT")
    private String approvalComment;

    /**
     * 审批时间
     */
    @Column(name = "approved_at")
    private Instant approvedAt;

    /**
     * 冲突任务ID列表（JSON数组）
     */
    @Column(name = "conflict_task_ids", columnDefinition = "TEXT")
    private String conflictTaskIds;

    /**
     * 关联任务ID列表（用于批量操作，JSON数组）
     */
    @Column(name = "related_task_ids", columnDefinition = "TEXT")
    private String relatedTaskIds;

    /**
     * 批次ID（用于批量操作）
     */
    @Column(name = "batch_id", length = 36)
    private String batchId;

    /**
     * 扩展属性（JSON格式）
     */
    @Column(name = "properties", columnDefinition = "TEXT")
    private String properties;

    /**
     * 获取任务ID
     */
    public String getId() {
        return id;
    }

    /**
     * 设置任务ID
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * 获取资源类型
     */
    public String getResourceType() {
        return resourceType;
    }

    /**
     * 设置资源类型
     */
    public void setResourceType(String resourceType) {
        this.resourceType = resourceType;
    }

    /**
     * 获取资源ID
     */
    public String getResourceId() {
        return resourceId;
    }

    /**
     * 设置资源ID
     */
    public void setResourceId(String resourceId) {
        this.resourceId = resourceId;
    }

    /**
     * 获取操作类型
     */
    public String getOperationType() {
        return operationType;
    }

    /**
     * 设置操作类型
     */
    public void setOperationType(String operationType) {
        this.operationType = operationType;
    }

    /**
     * 获取提交者ID
     */
    public String getSubmitterId() {
        return submitterId;
    }

    /**
     * 设置提交者ID
     */
    public void setSubmitterId(String submitterId) {
        this.submitterId = submitterId;
    }

    /**
     * 获取提交者名称
     */
    public String getSubmitterName() {
        return submitterName;
    }

    /**
     * 设置提交者名称
     */
    public void setSubmitterName(String submitterName) {
        this.submitterName = submitterName;
    }

    /**
     * 获取资源数据
     */
    public String getResourceData() {
        return resourceData;
    }

    /**
     * 设置资源数据
     */
    public void setResourceData(String resourceData) {
        this.resourceData = resourceData;
    }

    /**
     * 获取变更说明
     */
    public String getChangeDescription() {
        return changeDescription;
    }

    /**
     * 设置变更说明
     */
    public void setChangeDescription(String changeDescription) {
        this.changeDescription = changeDescription;
    }

    /**
     * 获取优先级
     */
    public Integer getPriority() {
        return priority;
    }

    /**
     * 设置优先级
     */
    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    /**
     * 获取状态
     */
    public String getStatus() {
        return status;
    }

    /**
     * 设置状态
     */
    public void setStatus(String status) {
        this.status = status;
    }

    /**
     * 获取创建时间
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间
     */
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 获取更新时间
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置更新时间
     */
    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * 获取审批者ID
     */
    public String getApproverId() {
        return approverId;
    }

    /**
     * 设置审批者ID
     */
    public void setApproverId(String approverId) {
        this.approverId = approverId;
    }

    /**
     * 获取审批意见
     */
    public String getApprovalComment() {
        return approvalComment;
    }

    /**
     * 设置审批意见
     */
    public void setApprovalComment(String approvalComment) {
        this.approvalComment = approvalComment;
    }

    /**
     * 获取审批时间
     */
    public Instant getApprovedAt() {
        return approvedAt;
    }

    /**
     * 设置审批时间
     */
    public void setApprovedAt(Instant approvedAt) {
        this.approvedAt = approvedAt;
    }

    /**
     * 获取冲突任务ID列表
     */
    public String getConflictTaskIds() {
        return conflictTaskIds;
    }

    /**
     * 设置冲突任务ID列表
     */
    public void setConflictTaskIds(String conflictTaskIds) {
        this.conflictTaskIds = conflictTaskIds;
    }

    /**
     * 获取关联任务ID列表
     */
    public String getRelatedTaskIds() {
        return relatedTaskIds;
    }

    /**
     * 设置关联任务ID列表
     */
    public void setRelatedTaskIds(String relatedTaskIds) {
        this.relatedTaskIds = relatedTaskIds;
    }

    /**
     * 获取批次ID
     */
    public String getBatchId() {
        return batchId;
    }

    /**
     * 设置批次ID
     */
    public void setBatchId(String batchId) {
        this.batchId = batchId;
    }

    /**
     * 获取扩展属性
     */
    public String getProperties() {
        return properties;
    }

    /**
     * 设置扩展属性
     */
    public void setProperties(String properties) {
        this.properties = properties;
    }

    /**
     * 是否为待处理状态
     */
    public boolean isPending() {
        return "PENDING".equals(status);
    }

    /**
     * 是否已批准
     */
    public boolean isApproved() {
        return "APPROVED".equals(status);
    }

    /**
     * 是否已拒绝
     */
    public boolean isRejected() {
        return "REJECTED".equals(status);
    }

    /**
     * 是否已合并
     */
    public boolean isMerged() {
        return "MERGED".equals(status);
    }

    /**
     * 是否有冲突
     */
    public boolean hasConflict() {
        return "CONFLICT".equals(status);
    }

    /**
     * 批准任务
     */
    public void approve(String approverId, String comment) {
        this.status = "APPROVED";
        this.approverId = approverId;
        this.approvalComment = comment;
        this.approvedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 拒绝任务
     */
    public void reject(String approverId, String comment) {
        this.status = "REJECTED";
        this.approverId = approverId;
        this.approvalComment = comment;
        this.approvedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 标记为已合并
     */
    public void markAsMerged() {
        this.status = "MERGED";
        this.updatedAt = Instant.now();
    }

    /**
     * 标记为冲突
     */
    public void markAsConflict(String conflictTaskIds) {
        this.status = "CONFLICT";
        this.conflictTaskIds = conflictTaskIds;
        this.updatedAt = Instant.now();
    }

    @Override
    public String toString() {
        return "ResourceUpdateTaskEntity{" +
                "id='" + id + '\'' +
                ", resourceType='" + resourceType + '\'' +
                ", resourceId='" + resourceId + '\'' +
                ", operationType='" + operationType + '\'' +
                ", submitterId='" + submitterId + '\'' +
                ", status='" + status + '\'' +
                ", priority=" + priority +
                ", createdAt=" + createdAt +
                '}';
    }
}
