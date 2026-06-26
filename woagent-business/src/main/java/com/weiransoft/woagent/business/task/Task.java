package com.weiransoft.woagent.business.task;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 业务任务类
 * 继承 core 模块的统一 Task 基类，添加业务特定功能
 * 
 * 此类提供业务模块特定的功能：
 * - 业务特定的优先级枚举（TaskPriority）
 * - 业务特定的类型枚举（TaskType）
 * - 业务特定的分配类型枚举（TaskAssigneeType）
 * - 兼容旧代码的时间戳方法（long 类型）
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class Task extends com.weiransoft.woagent.core.collaboration.Task {
    
    /**
     * 业务优先级枚举
     */
    private TaskPriority businessPriority;
    
    /**
     * 业务类型枚举
     */
    private TaskType businessType;
    
    /**
     * 业务分配类型枚举
     */
    private TaskAssigneeType businessAssigneeType;
    
    /**
     * 构造方法 - 完整参数
     * 
     * @param id 任务 ID
     * @param title 任务标题
     * @param description 任务描述
     * @param status 任务状态
     * @param priority 任务优先级
     * @param type 任务类型
     * @param parentTaskId 父任务 ID
     * @param subtasks 子任务 ID 列表
     * @param dependencies 依赖任务 ID 列表
     * @param assigneeType 任务分配类型
     * @param assignees 任务分配对象列表
     */
    public Task(String id, String title, String description, TaskStatus status, 
                TaskPriority priority, TaskType type, String parentTaskId, 
                List<String> subtasks, List<String> dependencies, 
                TaskAssigneeType assigneeType, List<String> assignees) {
        super(id, title, description, status,
              priority != null ? priority.getLevel() : 0,
              type != null ? type.name() : null,
              assigneeType != null ? assigneeType.name() : null,
              assignees);
        this.businessPriority = priority;
        this.businessType = type;
        this.businessAssigneeType = assigneeType;
        super.setParentTaskId(parentTaskId);
        super.setSubtasks(subtasks != null ? subtasks : List.of());
        super.setDependencies(dependencies != null ? dependencies : List.of());
    }
    
    /**
     * 构造方法 - 简化版本
     * 
     * @param id 任务 ID
     * @param title 任务标题
     * @param description 任务描述
     * @param status 任务状态
     */
    public Task(String id, String title, String description, TaskStatus status) {
        super(id, title, description, status, 0, null, null, List.of());
        this.businessPriority = TaskPriority.LOW;
        this.businessType = TaskType.ROUTINE;
        this.businessAssigneeType = TaskAssigneeType.UNASSIGNED;
        super.setParentTaskId(null);
        super.setSubtasks(List.of());
        super.setDependencies(List.of());
    }
    
    /**
     * 默认构造方法
     */
    public Task() {
        super();
        this.businessPriority = TaskPriority.LOW;
        this.businessType = TaskType.ROUTINE;
        this.businessAssigneeType = TaskAssigneeType.UNASSIGNED;
        super.setParentTaskId(null);
        super.setSubtasks(List.of());
        super.setDependencies(List.of());
    }
    
    // ========== 业务特定字段的 Getter 和 Setter ==========
    
    /**
     * 获取业务优先级枚举
     * @return 业务优先级
     */
    public TaskPriority getBusinessPriority() {
        return businessPriority;
    }
    
    /**
     * 设置业务优先级枚举
     * @param businessPriority 业务优先级
     */
    public void setBusinessPriority(TaskPriority businessPriority) {
        this.businessPriority = businessPriority;
        // 同步更新父类的 priority 字段
        if (businessPriority != null) {
            super.setPriority(businessPriority.getLevel());
        }
    }
    
    /**
     * 获取业务类型枚举
     * @return 业务类型
     */
    public TaskType getBusinessType() {
        return businessType;
    }
    
    /**
     * 设置业务类型枚举
     * @param businessType 业务类型
     */
    public void setBusinessType(TaskType businessType) {
        this.businessType = businessType;
        // 同步更新父类的 taskType 字段
        if (businessType != null) {
            super.setTaskType(businessType.name());
        }
    }
    
    /**
     * 获取业务分配类型枚举
     * @return 业务分配类型
     */
    public TaskAssigneeType getBusinessAssigneeType() {
        return businessAssigneeType;
    }
    
    /**
     * 设置业务分配类型枚举
     * @param businessAssigneeType 业务分配类型
     */
    public void setBusinessAssigneeType(TaskAssigneeType businessAssigneeType) {
        this.businessAssigneeType = businessAssigneeType;
        // 同步更新父类的 assigneeType 字段
        if (businessAssigneeType != null) {
            super.setAssigneeType(businessAssigneeType.name());
        }
    }
    
    // ========== 兼容旧代码的方法 ==========
    
    /**
     * 兼容旧代码：获取父任务 ID
     * 注意：此方法已被父类实现，这里为了向后兼容保留
     * @return 父任务 ID
     */
    @Override
    public String getParentTaskId() {
        return super.getParentTaskId();
    }
    
    /**
     * 兼容旧代码：设置父任务 ID
     * @param parentTaskId 父任务 ID
     */
    @Override
    public void setParentTaskId(String parentTaskId) {
        super.setParentTaskId(parentTaskId);
    }
    
    /**
     * 兼容旧代码：获取子任务列表
     * @return 子任务列表
     */
    @Override
    public List<String> getSubtasks() {
        return super.getSubtasks() != null ? super.getSubtasks() : List.of();
    }
    
    /**
     * 兼容旧代码：设置子任务列表
     * @param subtasks 子任务列表
     */
    @Override
    public void setSubtasks(List<String> subtasks) {
        super.setSubtasks(subtasks);
    }
    
    /**
     * 兼容旧代码：获取依赖任务列表
     * @return 依赖任务列表
     */
    @Override
    public List<String> getDependencies() {
        return super.getDependencies() != null ? super.getDependencies() : List.of();
    }
    
    /**
     * 兼容旧代码：设置依赖任务列表
     * @param dependencies 依赖任务列表
     */
    @Override
    public void setDependencies(List<String> dependencies) {
        super.setDependencies(dependencies);
    }
    
    /**
     * 兼容旧代码：获取任务类型（返回枚举）
     * @return 任务类型枚举
     */
    public TaskType getBusinessTypeEnum() {
        if (businessType != null) {
            return businessType;
        }
        // 从父类的 taskType 字符串转换
        String typeStr = super.getTaskType();
        if (typeStr != null) {
            try {
                return TaskType.valueOf(typeStr);
            } catch (IllegalArgumentException e) {
                return TaskType.ROUTINE;
            }
        }
        return TaskType.ROUTINE;
    }
    
    /**
     * 兼容旧代码：设置任务类型
     * @param type 任务类型
     */
    public void setBusinessTypeEnum(TaskType type) {
        setBusinessType(type);
    }
    
    /**
     * 兼容旧代码：获取任务分配类型（返回枚举）
     * @return 任务分配类型枚举
     */
    public TaskAssigneeType getBusinessAssigneeTypeEnum() {
        if (businessAssigneeType != null) {
            return businessAssigneeType;
        }
        // 从父类的 assigneeType 字符串转换
        String typeStr = super.getAssigneeType();
        if (typeStr != null) {
            try {
                return TaskAssigneeType.valueOf(typeStr);
            } catch (IllegalArgumentException e) {
                return TaskAssigneeType.UNASSIGNED;
            }
        }
        return TaskAssigneeType.UNASSIGNED;
    }
    
    /**
     * 兼容旧代码：设置任务分配类型
     * @param assigneeType 任务分配类型
     */
    public void setBusinessAssigneeTypeEnum(TaskAssigneeType assigneeType) {
        setBusinessAssigneeType(assigneeType);
    }
    
    /**
     * 兼容旧代码：获取优先级（返回枚举）
     * @return 任务优先级枚举
     */
    public TaskPriority getBusinessPriorityEnum() {
        if (businessPriority != null) {
            return businessPriority;
        }
        // 从父类的 priority 数值转换
        int priorityLevel = super.getPriority();
        return TaskPriority.fromLevel(priorityLevel);
    }
    
    /**
     * 兼容旧代码：设置优先级
     * @param priority 任务优先级
     */
    public void setBusinessPriorityEnum(TaskPriority priority) {
        setBusinessPriority(priority);
    }
    
    /**
     * 兼容旧代码：获取创建时间（毫秒时间戳）
     * @return 创建时间戳
     */
    public long getCreatedAtMillis() {
        Instant instant = super.getCreatedAt();
        return instant != null ? instant.toEpochMilli() : 0L;
    }
    
    /**
     * 兼容旧代码：获取更新时间（毫秒时间戳）
     * @return 更新时间戳
     */
    public long getUpdatedAtMillis() {
        Instant instant = super.getUpdatedAt();
        return instant != null ? instant.toEpochMilli() : 0L;
    }
    
    /**
     * 兼容旧代码：设置创建时间（毫秒时间戳）
     * @param timestamp 时间戳
     */
    public void setCreatedAtMillis(long timestamp) {
        super.setCreatedAt(Instant.ofEpochMilli(timestamp));
    }
    
    /**
     * 兼容旧代码：设置更新时间（毫秒时间戳）
     * @param timestamp 时间戳
     */
    public void setUpdatedAtMillis(long timestamp) {
        super.setUpdatedAt(Instant.ofEpochMilli(timestamp));
    }
    
    /**
     * 兼容旧代码：获取创建时间（LocalDateTime）
     * @return 创建时间
     */
    public LocalDateTime getCreatedAtDateTime() {
        Instant instant = super.getCreatedAt();
        return instant != null ? LocalDateTime.ofInstant(instant, java.time.ZoneId.systemDefault()) : null;
    }
    
    /**
     * 兼容旧代码：获取更新时间（LocalDateTime）
     * @return 更新时间
     */
    public LocalDateTime getUpdatedAtDateTime() {
        Instant instant = super.getUpdatedAt();
        return instant != null ? LocalDateTime.ofInstant(instant, java.time.ZoneId.systemDefault()) : null;
    }
    
    // ========== 辅助方法 ==========
    
    /**
     * 从父类 Task 创建业务 Task
     * 
     * @param parentTask 父类 Task
     * @return 业务 Task
     */
    public static Task fromParent(com.weiransoft.woagent.core.collaboration.Task parentTask) {
        if (parentTask instanceof Task) {
            return (Task) parentTask;
        }
        
        Task businessTask = new Task();
        businessTask.setId(parentTask.getId());
        businessTask.setTitle(parentTask.getTitle());
        businessTask.setDescription(parentTask.getDescription());
        businessTask.setStatus(parentTask.getStatus());
        businessTask.setPriority(parentTask.getPriority());
        businessTask.setTaskType(parentTask.getTaskType());
        businessTask.setParentTaskId(parentTask.getParentTaskId());
        businessTask.setSubtasks(parentTask.getSubtasks());
        businessTask.setDependencies(parentTask.getDependencies());
        businessTask.setAssigneeType(parentTask.getAssigneeType());
        businessTask.setAssignees(parentTask.getAssignees());
        businessTask.setMetadata(parentTask.getMetadata());
        
        return businessTask;
    }
    
    /**
     * 转换为父类 Task（实际就是自身）
     * 
     * @return 父类 Task
     */
    public com.weiransoft.woagent.core.collaboration.Task toParentTask() {
        return this;
    }
}
