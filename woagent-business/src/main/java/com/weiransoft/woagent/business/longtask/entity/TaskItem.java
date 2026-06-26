package com.weiransoft.woagent.business.longtask.entity;

import com.weiransoft.woagent.business.longtask.enums.TaskItemStatus;
import com.weiransoft.woagent.business.longtask.enums.TaskPriority;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;

/**
 * 任务项实体
 * 表示任务清单中的具体任务项
 *
 * 功能说明：
 * 1. 任务项添加和管理 - 支持创建、更新、删除任务项
 * 2. 依赖关系处理 - 支持任务依赖管理，只有依赖任务完成后才能执行
 * 3. 进度跟踪 - 支持进度百分比和工时跟踪
 * 4. 优先级排序 - 支持按优先级排序执行
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
@Entity
@Table(name = "task_items")
public class TaskItem {

    /** 任务项唯一标识 */
    @Id
    @Column(name = "id", nullable = false, unique = true, length = 64)
    private String taskId;

    /** 关联的任务清单ID */
    @Column(name = "task_list_id", nullable = false, length = 64)
    private String taskListId;

    /** 任务标题 */
    @Column(name = "title", nullable = false, length = 500)
    private String title;

    /** 任务描述 */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /** 任务状态 */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private TaskItemStatus status;

    /** 优先级 */
    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 32)
    private TaskPriority priority;

    /** 负责的Agent ID */
    @Column(name = "assigned_agent", length = 64)
    private String assignedAgent;

    /** 创建者 */
    @Column(name = "created_by", length = 64)
    private String createdBy;

    /** 依赖的任务ID列表 - JSON格式存储 */
    @Column(name = "depends_on", columnDefinition = "TEXT")
    private String dependsOnJson;

    /** 预估工时(小时) */
    @Column(name = "estimated_hours")
    private double estimatedHours;

    /** 实际工时(小时) */
    @Column(name = "actual_hours")
    private double actualHours;

    /** 创建时间 */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /** 开始时间 */
    @Column(name = "started_at")
    private Instant startedAt;

    /** 完成时间 */
    @Column(name = "completed_at")
    private Instant completedAt;

    /** 任务分类 */
    @Column(name = "category", length = 64)
    private String category;

    /** 任务标签 - JSON数组格式存储 */
    @Column(name = "tags", columnDefinition = "TEXT")
    private String tagsJson;

    /** 备注 */
    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    /** 任务执行结果 - JSON格式存储 */
    @Column(name = "result", columnDefinition = "TEXT")
    private String resultJson;

    // ==================== 构造函数 ====================

    /**
     * 默认构造函数
     * JPA要求
     */
    public TaskItem() {
        this.status = TaskItemStatus.PENDING;
        this.priority = TaskPriority.MEDIUM;
        this.createdAt = Instant.now();
        this.estimatedHours = 0.0;
        this.actualHours = 0.0;
    }

    /**
     * 基础构造函数
     *
     * @param taskId 任务ID
     * @param taskListId 任务清单ID
     * @param title 任务标题
     */
    public TaskItem(String taskId, String taskListId, String title) {
        this();
        this.taskId = taskId;
        this.taskListId = taskListId;
        this.title = title;
    }

    // ==================== 业务方法 ====================

    /**
     * 更新任务状态
     *
     * @param newStatus 新的状态
     */
    public void updateStatus(TaskItemStatus newStatus) {
        this.status = newStatus;

        // 状态变更时更新相关时间
        if (newStatus == TaskItemStatus.IN_PROGRESS && this.startedAt == null) {
            this.startedAt = Instant.now();
        } else if (newStatus == TaskItemStatus.COMPLETED && this.completedAt == null) {
            this.completedAt = Instant.now();
        }
    }

    /**
     * 检查任务是否可以开始执行
     * 只有当所有依赖任务都完成时才能开始
     *
     * @param completedTaskIds 已完成的任务ID集合
     * @return 如果可以开始执行返回true
     */
    public boolean canStart(List<String> completedTaskIds) {
        if (status != TaskItemStatus.PENDING) {
            return false;
        }
        // 检查依赖关系：解析 dependsOnJson 获取依赖任务列表
        List<String> dependencyIds = getDependencyIds();
        // 没有依赖关系的任务可以直接开始
        if (dependencyIds.isEmpty()) {
            return true;
        }
        // 所有依赖任务都必须在已完成列表中
        if (completedTaskIds == null || completedTaskIds.isEmpty()) {
            return false;
        }
        return new java.util.HashSet<>(completedTaskIds).containsAll(dependencyIds);
    }

    /**
     * 解析依赖任务 ID 列表
     * 从 dependsOnJson JSON 字段中提取依赖的任务 ID
     *
     * @return 依赖的任务 ID 列表
     */
    private List<String> getDependencyIds() {
        if (dependsOnJson == null || dependsOnJson.trim().isEmpty()) {
            return List.of();
        }
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            com.fasterxml.jackson.core.type.TypeReference<List<String>> typeRef =
                new com.fasterxml.jackson.core.type.TypeReference<List<String>>() {};
            return mapper.readValue(dependsOnJson, typeRef);
        } catch (Exception e) {
            return List.of();
        }
    }

    /**
     * 获取未完成的依赖任务 ID 列表
     *
     * @param completedTaskIds 已完成的任务 ID 集合
     * @return 未完成的依赖任务 ID 列表
     */
    public List<String> getUnmetDependencies(List<String> completedTaskIds) {
        List<String> dependencyIds = getDependencyIds();
        if (dependencyIds.isEmpty()) {
            return List.of();
        }
        java.util.Set<String> completed = completedTaskIds != null
            ? new java.util.HashSet<>(completedTaskIds)
            : java.util.Set.of();
        return dependencyIds.stream()
            .filter(id -> !completed.contains(id))
            .toList();
    }

    /**
     * 标记任务为进行中
     */
    public void markInProgress() {
        if (this.status == TaskItemStatus.PENDING) {
            this.startedAt = Instant.now();
            this.status = TaskItemStatus.IN_PROGRESS;
        }
    }

    /**
     * 标记任务为已完成
     */
    public void markCompleted() {
        this.completedAt = Instant.now();
        this.status = TaskItemStatus.COMPLETED;
    }

    /**
     * 标记任务为被阻塞
     */
    public void markBlocked() {
        this.status = TaskItemStatus.BLOCKED;
    }

    /**
     * 标记任务为已取消
     */
    public void markCancelled() {
        this.status = TaskItemStatus.CANCELLED;
    }

    /**
     * 计算任务完成百分比
     *
     * @return 完成百分比 (0-100)
     */
    public double calculateProgress() {
        if (status == TaskItemStatus.COMPLETED) {
            return 100.0;
        }
        if (status == TaskItemStatus.PENDING) {
            return 0.0;
        }
        // 进行中状态根据实际工时和预估工时计算
        if (estimatedHours > 0) {
            return Math.min(99.0, (actualHours / estimatedHours) * 100);
        }
        return 50.0; // 无法计算时返回默认值
    }

    /**
     * 分配任务给Agent
     *
     * @param agentId Agent ID
     */
    public void assignTo(String agentId) {
        this.assignedAgent = agentId;
    }

    /**
     * 记录实际工时
     *
     * @param hours 工时(小时)
     */
    public void recordActualHours(double hours) {
        this.actualHours = Math.max(0, hours);
    }

    /**
     * 检查是否为高优先级任务
     *
     * @return 如果是高优先级返回true
     */
    public boolean isHighPriority() {
        return priority != null && priority.isHighPriority();
    }

    /**
     * 检查是否为紧急任务
     *
     * @return 如果是紧急任务返回true
     */
    public boolean isCritical() {
        return priority != null && priority.isCritical();
    }

    // ==================== Getters and Setters ====================

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getTaskListId() {
        return taskListId;
    }

    public void setTaskListId(String taskListId) {
        this.taskListId = taskListId;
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

    public TaskItemStatus getStatus() {
        return status;
    }

    public void setStatus(TaskItemStatus status) {
        this.status = status;
    }

    public TaskPriority getPriority() {
        return priority;
    }

    public void setPriority(TaskPriority priority) {
        this.priority = priority;
    }

    public String getAssignedAgent() {
        return assignedAgent;
    }

    public void setAssignedAgent(String assignedAgent) {
        this.assignedAgent = assignedAgent;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getDependsOnJson() {
        return dependsOnJson;
    }

    public void setDependsOnJson(String dependsOnJson) {
        this.dependsOnJson = dependsOnJson;
    }

    public double getEstimatedHours() {
        return estimatedHours;
    }

    public void setEstimatedHours(double estimatedHours) {
        this.estimatedHours = estimatedHours;
    }

    public double getActualHours() {
        return actualHours;
    }

    public void setActualHours(double actualHours) {
        this.actualHours = actualHours;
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

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getTagsJson() {
        return tagsJson;
    }

    public void setTagsJson(String tagsJson) {
        this.tagsJson = tagsJson;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public String getResultJson() {
        return resultJson;
    }

    public void setResultJson(String resultJson) {
        this.resultJson = resultJson;
    }

    /**
     * 生成任务摘要信息
     *
     * @return 摘要字符串
     */
    public String toSummary() {
        return String.format("TaskItem[id=%s, title=%s, status=%s, priority=%s, agent=%s]",
                taskId, title, status, priority, assignedAgent);
    }
}