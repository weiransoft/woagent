package com.weiransoft.woagent.business.task.entity;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.business.task.TaskPriority;
import com.weiransoft.woagent.business.task.TaskType;
import com.weiransoft.woagent.business.task.TaskAssigneeType;
import jakarta.persistence.*;
import java.util.List;

/**
 * 任务实体类，对应数据库表
 */
@Entity
@Table(name = "tasks", indexes = {
    @Index(name = "idx_status", columnList = "status"),
    @Index(name = "idx_creator_id", columnList = "creator_id"),
    @Index(name = "idx_created_at", columnList = "created_at"),
    @Index(name = "idx_status_creator", columnList = "status,creator_id"),
    @Index(name = "idx_project_name", columnList = "project_name"),
    @Index(name = "idx_assignee_type", columnList = "assignee_type"),
    @Index(name = "idx_priority", columnList = "priority"),
    @Index(name = "idx_parent_task_id", columnList = "parent_task_id")
})
public class TaskEntity {

    @Id
    @Column(name = "id", nullable = false, unique = true)
    private String id;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private TaskStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false)
    private TaskPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private TaskType type;

    @Column(name = "parent_task_id")
    private String parentTaskId;

    @ElementCollection
    @CollectionTable(name = "task_subtasks", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "subtask_id")
    private List<String> subtasks;

    @ElementCollection
    @CollectionTable(name = "task_dependencies", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "dependency_id")
    private List<String> dependencies;

    @Enumerated(EnumType.STRING)
    @Column(name = "assignee_type", nullable = false)
    private TaskAssigneeType assigneeType;

    @ElementCollection
    @CollectionTable(name = "task_assignees", joinColumns = @JoinColumn(name = "task_id"))
    @Column(name = "assignee_id")
    private List<String> assignees;

    @Column(name = "created_at", nullable = false)
    private long createdAt;

    @Column(name = "updated_at", nullable = false)
    private long updatedAt;

    @Column(name = "estimated_time")
    private long estimatedTime;

    @Column(name = "actual_time")
    private long actualTime;

    @Column(name = "progress")
    private int progress;

    @Column(name = "creator_id")
    private String creatorId;

    @Column(name = "last_modified_by")
    private String lastModifiedBy;

    // 资源更新任务相关字段
    @Column(name = "resource_type", length = 20)
    private String resourceType;

    @Column(name = "resource_id", length = 36)
    private String resourceId;

    @Column(name = "operation_type", length = 20)
    private String operationType;

    @Column(name = "resource_data", columnDefinition = "TEXT")
    private String resourceData;

    @Column(name = "change_description", columnDefinition = "TEXT")
    private String changeDescription;

    @Column(name = "conflict_task_ids", columnDefinition = "TEXT")
    private String conflictTaskIds;

    @Column(name = "related_task_ids", columnDefinition = "TEXT")
    private String relatedTaskIds;

    @Column(name = "batch_id", length = 36)
    private String batchId;

    @Column(name = "approval_request_id", length = 36)
    private String approvalRequestId;

    // 项目相关字段
    @Column(name = "project_name", length = 100)
    private String projectName;

    @Column(name = "file_path", columnDefinition = "TEXT")
    private String filePath;

    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) { this.status = status; }
    public TaskPriority getPriority() { return priority; }
    public void setPriority(TaskPriority priority) { this.priority = priority; }
    public TaskType getType() { return type; }
    public void setType(TaskType type) { this.type = type; }
    public String getParentTaskId() { return parentTaskId; }
    public void setParentTaskId(String parentTaskId) { this.parentTaskId = parentTaskId; }
    public List<String> getSubtasks() { return subtasks; }
    public void setSubtasks(List<String> subtasks) { this.subtasks = subtasks; }
    public List<String> getDependencies() { return dependencies; }
    public void setDependencies(List<String> dependencies) { this.dependencies = dependencies; }
    public TaskAssigneeType getAssigneeType() { return assigneeType; }
    public void setAssigneeType(TaskAssigneeType assigneeType) { this.assigneeType = assigneeType; }
    public List<String> getAssignees() { return assignees; }
    public void setAssignees(List<String> assignees) { this.assignees = assignees; }
    public long getCreatedAt() { return createdAt; }
    public void setCreatedAt(long createdAt) { this.createdAt = createdAt; }
    public long getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(long updatedAt) { this.updatedAt = updatedAt; }
    public long getEstimatedTime() { return estimatedTime; }
    public void setEstimatedTime(long estimatedTime) { this.estimatedTime = estimatedTime; }
    public long getActualTime() { return actualTime; }
    public void setActualTime(long actualTime) { this.actualTime = actualTime; }
    public int getProgress() { return progress; }
    public void setProgress(int progress) { this.progress = progress; }
    public String getCreatorId() { return creatorId; }
    public void setCreatorId(String creatorId) { this.creatorId = creatorId; }
    public String getLastModifiedBy() { return lastModifiedBy; }
    public void setLastModifiedBy(String lastModifiedBy) { this.lastModifiedBy = lastModifiedBy; }
    
    // 资源更新任务相关getter和setter
    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) { this.resourceType = resourceType; }
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) { this.resourceId = resourceId; }
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) { this.operationType = operationType; }
    public String getResourceData() { return resourceData; }
    public void setResourceData(String resourceData) { this.resourceData = resourceData; }
    public String getChangeDescription() { return changeDescription; }
    public void setChangeDescription(String changeDescription) { this.changeDescription = changeDescription; }
    public String getConflictTaskIds() { return conflictTaskIds; }
    public void setConflictTaskIds(String conflictTaskIds) { this.conflictTaskIds = conflictTaskIds; }
    public String getRelatedTaskIds() { return relatedTaskIds; }
    public void setRelatedTaskIds(String relatedTaskIds) { this.relatedTaskIds = relatedTaskIds; }
    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) { this.batchId = batchId; }
    public String getApprovalRequestId() { return approvalRequestId; }
    public void setApprovalRequestId(String approvalRequestId) { this.approvalRequestId = approvalRequestId; }
    
    // 项目相关getter和setter
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) { this.filePath = filePath; }
}
