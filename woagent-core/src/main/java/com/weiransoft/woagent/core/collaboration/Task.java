package com.weiransoft.woagent.core.collaboration;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Collections;

/**
 * 任务基类
 * 表示通用任务的基本属性和行为
 * 
 * @author WoAgent Team
 * @version 1.0
 */
public abstract class Task {
    
    /**
     * 任务 ID（唯一标识）
     */
    protected String id;
    
    /**
     * 任务标题
     */
    protected String title;
    
    /**
     * 任务名称（别名）
     */
    protected String name;
    
    /**
     * 任务描述
     */
    protected String description;
    
    /**
     * 任务状态
     */
    protected TaskStatus status;
    
    /**
     * 任务优先级（数值）
     */
    protected int priority;
    
    /**
     * 任务类型
     */
    protected String taskType;
    
    /**
     * 父任务 ID
     */
    protected String parentTaskId;
    
    /**
     * 子任务 ID 列表
     */
    protected List<String> subtasks;
    
    /**
     * 依赖任务 ID 列表
     */
    protected List<String> dependencies;
    
    /**
     * 任务创建时间
     */
    protected Instant createdAt;
    
    /**
     * 任务开始时间
     */
    protected Instant startedAt;
    
    /**
     * 任务完成时间
     */
    protected Instant completedAt;
    
    /**
     * 任务分配类型
     */
    protected String assigneeType;
    
    /**
     * 任务分配人列表
     */
    protected List<String> assignees;
    
    /**
     * 任务创建人
     */
    protected String creator;
    
    /**
     * 任务最后更新时间
     */
    protected Instant updatedAt;
    
    /**
     * 任务元数据
     */
    protected Map<String, Object> metadata;
    
    // ========== 资源更新任务相关字段 ==========
    
    /**
     * 资源类型
     */
    protected String resourceType;
    
    /**
     * 资源 ID
     */
    protected String resourceId;
    
    /**
     * 操作类型
     */
    protected String operationType;
    
    /**
     * 资源数据（JSON 字符串）
     */
    protected String resourceData;
    
    /**
     * 变更描述
     */
    protected String changeDescription;
    
    /**
     * 冲突任务 ID 列表（逗号分隔）
     */
    protected String conflictTaskIds;
    
    /**
     * 关联任务 ID 列表（逗号分隔）
     */
    protected String relatedTaskIds;
    
    /**
     * 批次 ID
     */
    protected String batchId;
    
    /**
     * 审批请求 ID
     */
    protected String approvalRequestId;
    
    // ========== Business 特有字段 ==========
    
    /**
     * 文件路径（相对路径）
     */
    protected String filePath;
    
    /**
     * 项目名称
     */
    protected String projectName;
    
    /**
     * 构造方法（受保护，子类调用）
     */
    protected Task() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
    }
    
    /**
     * 完整构造方法
     * 
     * @param id 任务 ID
     * @param title 任务标题
     * @param description 任务描述
     * @param status 任务状态
     * @param priority 优先级数值
     * @param taskType 任务类型
     * @param assigneeType 分配类型
     * @param assignees 分配人列表
     */
    protected Task(String id, String title, String description, TaskStatus status,
                   int priority, String taskType, String assigneeType, List<String> assignees) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.status = status;
        this.priority = priority;
        this.taskType = taskType;
        this.assigneeType = assigneeType;
        this.assignees = assignees != null ? assignees : Collections.emptyList();
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
    }
    
    // ========== Getter 和 Setter 方法 ==========
    
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getTitle() { return title; }
    public void setTitle(String title) { 
        this.title = title;
        this.updatedAt = Instant.now();
    }
    
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    
    public String getDescription() { return description; }
    public void setDescription(String description) {
        this.description = description;
        this.updatedAt = Instant.now();
    }
    
    public TaskStatus getStatus() { return status; }
    public void setStatus(TaskStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }
    
    public int getPriority() { return priority; }
    public void setPriority(int priority) {
        this.priority = priority;
        this.updatedAt = Instant.now();
    }
    
    public String getTaskType() { return taskType; }
    public void setTaskType(String taskType) {
        this.taskType = taskType;
        this.updatedAt = Instant.now();
    }
    
    public String getParentTaskId() { return parentTaskId; }
    public void setParentTaskId(String parentTaskId) {
        this.parentTaskId = parentTaskId;
        this.updatedAt = Instant.now();
    }
    
    public List<String> getSubtasks() { return subtasks; }
    public void setSubtasks(List<String> subtasks) {
        this.subtasks = subtasks;
        this.updatedAt = Instant.now();
    }
    
    public List<String> getDependencies() { return dependencies; }
    public void setDependencies(List<String> dependencies) {
        this.dependencies = dependencies;
        this.updatedAt = Instant.now();
    }
    
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    
    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }
    
    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
    
    public String getAssigneeType() { return assigneeType; }
    public void setAssigneeType(String assigneeType) {
        this.assigneeType = assigneeType;
        this.updatedAt = Instant.now();
    }
    
    public List<String> getAssignees() { return assignees; }
    public void setAssignees(List<String> assignees) {
        this.assignees = assignees;
        this.updatedAt = Instant.now();
    }
    
    public String getCreator() { return creator; }
    public void setCreator(String creator) { this.creator = creator; }
    
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
    
    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }
    
    // 资源更新相关 Getter 和 Setter
    public String getResourceType() { return resourceType; }
    public void setResourceType(String resourceType) {
        this.resourceType = resourceType;
        this.updatedAt = Instant.now();
    }
    
    public String getResourceId() { return resourceId; }
    public void setResourceId(String resourceId) {
        this.resourceId = resourceId;
        this.updatedAt = Instant.now();
    }
    
    public String getOperationType() { return operationType; }
    public void setOperationType(String operationType) {
        this.operationType = operationType;
        this.updatedAt = Instant.now();
    }
    
    public String getResourceData() { return resourceData; }
    public void setResourceData(String resourceData) {
        this.resourceData = resourceData;
        this.updatedAt = Instant.now();
    }
    
    public String getChangeDescription() { return changeDescription; }
    public void setChangeDescription(String changeDescription) {
        this.changeDescription = changeDescription;
        this.updatedAt = Instant.now();
    }
    
    public String getConflictTaskIds() { return conflictTaskIds; }
    public void setConflictTaskIds(String conflictTaskIds) {
        this.conflictTaskIds = conflictTaskIds;
        this.updatedAt = Instant.now();
    }
    
    public String getRelatedTaskIds() { return relatedTaskIds; }
    public void setRelatedTaskIds(String relatedTaskIds) {
        this.relatedTaskIds = relatedTaskIds;
        this.updatedAt = Instant.now();
    }
    
    public String getBatchId() { return batchId; }
    public void setBatchId(String batchId) {
        this.batchId = batchId;
        this.updatedAt = Instant.now();
    }
    
    public String getApprovalRequestId() { return approvalRequestId; }
    public void setApprovalRequestId(String approvalRequestId) {
        this.approvalRequestId = approvalRequestId;
        this.updatedAt = Instant.now();
    }
    
    // Business 特有字段 Getter 和 Setter
    public String getFilePath() { return filePath; }
    public void setFilePath(String filePath) {
        this.filePath = filePath;
        this.updatedAt = Instant.now();
    }
    
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) {
        this.projectName = projectName;
        this.updatedAt = Instant.now();
    }
    
    /**
     * 获取优先级数值（兼容旧代码）
     * @return 优先级数值
     */
    public int getPriorityLevel() {
        return priority;
    }
    
    /**
     * 设置优先级数值（兼容旧代码）
     * @param level 优先级数值
     */
    public void setPriorityLevel(int level) {
        this.priority = level;
        this.updatedAt = Instant.now();
    }
}
