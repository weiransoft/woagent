package com.weiransoft.woagent.business.collaboration;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 资源更新任务
 * 用于表示需要更新的资源任务
 */
public class ResourceUpdateTask {

    /**
     * 任务ID
     */
    private final String id;

    /**
     * 资源ID
     */
    private final String resourceId;

    /**
     * 资源类型
     */
    private final String resourceType;

    /**
     * 任务状态
     */
    private TaskStatus status;

    /**
     * 创建时间
     */
    private final LocalDateTime createdAt;

    /**
     * 最后更新时间
     */
    private LocalDateTime updatedAt;

    /**
     * 任务数据
     */
    private Object data;

    /**
     * 批次ID
     */
    private String batchId;

    /**
     * 关联任务ID数组
     */
    private String[] relatedTaskIdArray;

    /**
     * 操作类型
     */
    private String operationType;

    /**
     * 是否有冲突
     */
    private boolean hasConflict;

    /**
     * 失败原因
     */
    private String failureReason;

    /**
     * 任务标题
     */
    private String title;

    /**
     * 任务描述
     */
    private String description;

    /**
     * 任务优先级
     */
    private Integer priority;

    /**
     * 任务类型
     */
    private String type;

    /**
     * 父任务ID
     */
    private String parentTaskId;

    /**
     * 子任务列表
     */
    private List<String> subtasks;

    /**
     * 依赖任务列表
     */
    private List<String> dependencies;

    /**
     * 分配类型
     */
    private String assigneeType;

    /**
     * 分配人列表
     */
    private List<String> assignees;

    /**
     * 资源数据
     */
    private String resourceData;

    /**
     * 变更描述
     */
    private String changeDescription;

    /**
     * 冲突任务ID列表
     */
    private List<String> conflictTaskIds;

    /**
     * 关联任务ID列表
     */
    private List<String> relatedTaskIds;

    /**
     * 审批请求ID
     */
    private String approvalRequestId;

    /**
     * 构造方法
     * @param resourceId 资源ID
     * @param resourceType 资源类型
     * @param data 任务数据
     */
    public ResourceUpdateTask(String resourceId, String resourceType, Object data) {
        this.id = UUID.randomUUID().toString();
        this.resourceId = resourceId;
        this.resourceType = resourceType;
        this.status = TaskStatus.PENDING;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.data = data;
        this.hasConflict = false;
    }

    /**
     * 获取任务ID
     * @return 任务ID
     */
    public String getId() {
        return id;
    }

    /**
     * 获取资源ID
     * @return 资源ID
     */
    public String getResourceId() {
        return resourceId;
    }

    /**
     * 获取资源类型
     * @return 资源类型
     */
    public String getResourceType() {
        return resourceType;
    }

    /**
     * 获取任务状态
     * @return 任务状态
     */
    public TaskStatus getStatus() {
        return status;
    }

    /**
     * 设置任务状态
     * @param status 任务状态
     */
    public void setStatus(TaskStatus status) {
        this.status = status;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取最后更新时间
     * @return 最后更新时间
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 获取任务数据
     * @return 任务数据
     */
    public Object getData() {
        return data;
    }

    /**
     * 设置任务数据
     * @param data 任务数据
     */
    public void setData(Object data) {
        this.data = data;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取批次ID
     * @return 批次ID
     */
    public String getBatchId() {
        return batchId;
    }

    /**
     * 设置批次ID
     * @param batchId 批次ID
     */
    public void setBatchId(String batchId) {
        this.batchId = batchId;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取关联任务ID数组
     * @return 关联任务ID数组
     */
    public String[] getRelatedTaskIdArray() {
        return relatedTaskIdArray;
    }

    /**
     * 设置关联任务ID数组
     * @param relatedTaskIdArray 关联任务ID数组
     */
    public void setRelatedTaskIdArray(String[] relatedTaskIdArray) {
        this.relatedTaskIdArray = relatedTaskIdArray;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取操作类型
     * @return 操作类型
     */
    public String getOperationType() {
        return operationType;
    }

    /**
     * 设置操作类型
     * @param operationType 操作类型
     */
    public void setOperationType(String operationType) {
        this.operationType = operationType;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 检查是否有冲突
     * @return 是否有冲突
     */
    public boolean hasConflict() {
        return hasConflict;
    }

    /**
     * 设置是否有冲突
     * @param hasConflict 是否有冲突
     */
    public void setHasConflict(boolean hasConflict) {
        this.hasConflict = hasConflict;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取失败原因
     * @return 失败原因
     */
    public String getFailureReason() {
        return failureReason;
    }

    /**
     * 设置失败原因
     * @param failureReason 失败原因
     */
    public void setFailureReason(String failureReason) {
        this.failureReason = failureReason;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 检查任务是否处于待处理状态
     * @return 是否处于待处理状态
     */
    public boolean isPending() {
        return status == TaskStatus.PENDING;
    }

    /**
     * 标记任务为执行中
     */
    public void markAsExecuting() {
        setStatus(TaskStatus.IN_PROGRESS);
    }

    /**
     * 标记任务为已完成
     */
    public void markAsCompleted() {
        setStatus(TaskStatus.COMPLETED);
    }

    /**
     * 标记任务为失败
     * @param reason 失败原因
     */
    public void markAsFailed(String reason) {
        setStatus(TaskStatus.FAILED);
        setFailureReason(reason);
    }

    /**
     * 标记任务为冲突
     * @param conflictTaskIds 冲突任务ID列表
     */
    public void markAsConflict(String[] conflictTaskIds) {
        this.hasConflict = true;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取任务标题
     * @return 任务标题
     */
    public String getTitle() {
        return title;
    }

    /**
     * 设置任务标题
     * @param title 任务标题
     */
    public void setTitle(String title) {
        this.title = title;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取任务描述
     * @return 任务描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置任务描述
     * @param description 任务描述
     */
    public void setDescription(String description) {
        this.description = description;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取任务优先级
     * @return 任务优先级
     */
    public Integer getPriority() {
        return priority;
    }

    /**
     * 设置任务优先级
     * @param priority 任务优先级
     */
    public void setPriority(Integer priority) {
        this.priority = priority;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取任务类型
     * @return 任务类型
     */
    public String getType() {
        return type;
    }

    /**
     * 设置任务类型
     * @param type 任务类型
     */
    public void setType(String type) {
        this.type = type;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取父任务ID
     * @return 父任务ID
     */
    public String getParentTaskId() {
        return parentTaskId;
    }

    /**
     * 设置父任务ID
     * @param parentTaskId 父任务ID
     */
    public void setParentTaskId(String parentTaskId) {
        this.parentTaskId = parentTaskId;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取子任务列表
     * @return 子任务列表
     */
    public List<String> getSubtasks() {
        return subtasks;
    }

    /**
     * 设置子任务列表
     * @param subtasks 子任务列表
     */
    public void setSubtasks(List<String> subtasks) {
        this.subtasks = subtasks;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取依赖任务列表
     * @return 依赖任务列表
     */
    public List<String> getDependencies() {
        return dependencies;
    }

    /**
     * 设置依赖任务列表
     * @param dependencies 依赖任务列表
     */
    public void setDependencies(List<String> dependencies) {
        this.dependencies = dependencies;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取分配类型
     * @return 分配类型
     */
    public String getAssigneeType() {
        return assigneeType;
    }

    /**
     * 设置分配类型
     * @param assigneeType 分配类型
     */
    public void setAssigneeType(String assigneeType) {
        this.assigneeType = assigneeType;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取分配人列表
     * @return 分配人列表
     */
    public List<String> getAssignees() {
        return assignees;
    }

    /**
     * 设置分配人列表
     * @param assignees 分配人列表
     */
    public void setAssignees(List<String> assignees) {
        this.assignees = assignees;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取资源数据
     * @return 资源数据
     */
    public String getResourceData() {
        return resourceData;
    }

    /**
     * 设置资源数据
     * @param resourceData 资源数据
     */
    public void setResourceData(String resourceData) {
        this.resourceData = resourceData;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取变更描述
     * @return 变更描述
     */
    public String getChangeDescription() {
        return changeDescription;
    }

    /**
     * 设置变更描述
     * @param changeDescription 变更描述
     */
    public void setChangeDescription(String changeDescription) {
        this.changeDescription = changeDescription;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取冲突任务ID列表
     * @return 冲突任务ID列表
     */
    public List<String> getConflictTaskIds() {
        return conflictTaskIds;
    }

    /**
     * 设置冲突任务ID列表
     * @param conflictTaskIds 冲突任务ID列表
     */
    public void setConflictTaskIds(List<String> conflictTaskIds) {
        this.conflictTaskIds = conflictTaskIds;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取关联任务ID列表
     * @return 关联任务ID列表
     */
    public List<String> getRelatedTaskIds() {
        return relatedTaskIds;
    }

    /**
     * 设置关联任务ID列表
     * @param relatedTaskIds 关联任务ID列表
     */
    public void setRelatedTaskIds(List<String> relatedTaskIds) {
        this.relatedTaskIds = relatedTaskIds;
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取审批请求ID
     * @return 审批请求ID
     */
    public String getApprovalRequestId() {
        return approvalRequestId;
    }

    /**
     * 设置审批请求ID
     * @param approvalRequestId 审批请求ID
     */
    public void setApprovalRequestId(String approvalRequestId) {
        this.approvalRequestId = approvalRequestId;
        this.updatedAt = LocalDateTime.now();
    }

    @Override
    public String toString() {
        return "ResourceUpdateTask{" +
                "id='" + id + '\'' +
                ", resourceId='" + resourceId + '\'' +
                ", resourceType='" + resourceType + '\'' +
                ", status=" + status +
                '}';
    }
}
