package com.weiransoft.woagent.core.collaboration;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Collections;

/**
 * 资源更新任务
 * 表示对资源的更新操作，作为任务协作的基本单元
 * 继承自通用Task类，扩展资源更新相关功能
 */
public class ResourceUpdateTask extends Task {

    /**
     * 提交者名称
     */
    private String submitterName;

    /**
     * 冲突任务ID列表
     */
    private String[] conflictTaskIds;

    /**
     * 关联任务ID列表（用于批量操作）
     */
    private String[] relatedTaskIds;

    /**
     * 扩展属性
     */
    private Map<String, Object> properties;

    /**
     * 构造方法
     * 
     * @param taskId 任务 ID
     * @param resourceType 资源类型
     * @param resourceId 资源 ID
     * @param operationType 操作类型
     * @param submitterId 提交者 ID
     */
    public ResourceUpdateTask(String taskId, String resourceType, String resourceId, 
                          String operationType, String submitterId) {
        super(
            taskId,
            "资源更新任务：" + resourceType + " - " + operationType,
            "资源更新操作",
            TaskStatus.PENDING,
            TaskPriority.MEDIUM,
            TaskType.RESOURCE_UPDATE,
            TaskAssigneeType.UNASSIGNED,
            Collections.singletonList(submitterId)
        );
        this.submitterName = submitterId;
        this.conflictTaskIds = new String[0];
        this.relatedTaskIds = new String[0];
        this.properties = new ConcurrentHashMap<>();
        
        // 设置资源更新相关字段
        this.setResourceType(resourceType);
        this.setResourceId(resourceId);
        this.setOperationType(operationType);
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
     * 获取冲突任务ID列表
     */
    public String[] getConflictTaskIdArray() {
        return conflictTaskIds;
    }

    /**
     * 设置冲突任务ID列表
     */
    public void setConflictTaskIdArray(String[] conflictTaskIds) {
        this.conflictTaskIds = conflictTaskIds;
        // 同时更新Task基类中的冲突任务ID字符串
        if (conflictTaskIds != null) {
            this.setConflictTaskIds(String.join(",", conflictTaskIds));
        } else {
            this.setConflictTaskIds(null);
        }
    }

    /**
     * 获取关联任务ID列表
     */
    public String[] getRelatedTaskIdArray() {
        return relatedTaskIds;
    }

    /**
     * 设置关联任务ID列表
     */
    public void setRelatedTaskIdArray(String[] relatedTaskIds) {
        this.relatedTaskIds = relatedTaskIds;
        // 同时更新Task基类中的关联任务ID字符串
        if (relatedTaskIds != null) {
            this.setRelatedTaskIds(String.join(",", relatedTaskIds));
        } else {
            this.setRelatedTaskIds(null);
        }
    }

    /**
     * 获取扩展属性
     */
    public Map<String, Object> getProperties() {
        return properties;
    }

    /**
     * 设置扩展属性
     */
    public void setProperties(Map<String, Object> properties) {
        this.properties = properties;
    }

    /**
     * 设置属性
     */
    public void setProperty(String key, Object value) {
        this.properties.put(key, value);
    }

    /**
     * 获取属性
     */
    public Object getProperty(String key) {
        return this.properties.get(key);
    }

    /**
     * 是否为待处理状态
     */
    public boolean isPending() {
        return TaskStatus.PENDING.equals(this.getStatus());
    }

    /**
     * 是否有冲突
     */
    public boolean hasConflict() {
        return TaskStatus.BLOCKED.equals(this.getStatus());
    }

    /**
     * 标记为执行中
     */
    public void markAsExecuting() {
        this.setStatus(TaskStatus.IN_PROGRESS);
    }

    /**
     * 标记为已完成
     */
    public void markAsCompleted() {
        this.setStatus(TaskStatus.COMPLETED);
    }

    /**
     * 标记为失败
     */
    public void markAsFailed(String errorMessage) {
        this.setStatus(TaskStatus.CANCELLED);
        this.setProperty("errorMessage", errorMessage);
    }

    /**
     * 标记为冲突
     */
    public void markAsConflict(String[] conflictTaskIds) {
        this.setStatus(TaskStatus.BLOCKED);
        this.setConflictTaskIdArray(conflictTaskIds);
    }

    @Override
    public String toString() {
        return "ResourceUpdateTask{" +
                "taskId='" + this.getId() + '\'' +
                ", resourceType='" + this.getResourceType() + '\'' +
                ", resourceId='" + this.getResourceId() + '\'' +
                ", operationType='" + this.getOperationType() + '\'' +
                ", submitterId='" + (this.getAssignees() != null && !this.getAssignees().isEmpty() ? this.getAssignees().get(0) : "unknown") + '\'' +
                ", status='" + this.getStatus() + '\'' +
                ", priority=" + this.getPriority() +
                ", approvalRequestId='" + this.getApprovalRequestId() + '\'' +
                '}';
    }
}
