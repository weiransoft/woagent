package com.weiransoft.woagent.core.context;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 任务定义
 * 任务的静态配置信息
 */
public class TaskDefinition {
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 任务类型
     */
    private TaskType taskType;
    
    /**
     * 任务目标
     */
    private String goal;
    
    /**
     * 任务要求
     */
    private String requirements;
    
    /**
     * 任务约束
     */
    private String constraints;
    
    /**
     * 任务优先级
     */
    private int priority;
    
    /**
     * 截止时间
     */
    private Instant deadline;
    
    /**
     * 元数据
     */
    private Map<String, Object> metadata;
    
    /**
     * 用户ID
     */
    private String userId;
    
    public String getTaskId() {
        return taskId;
    }
    
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }
    
    public TaskType getTaskType() {
        return taskType;
    }
    
    public void setTaskType(TaskType taskType) {
        this.taskType = taskType;
    }
    
    public String getGoal() {
        return goal;
    }
    
    public void setGoal(String goal) {
        this.goal = goal;
    }
    
    public String getRequirements() {
        return requirements;
    }
    
    public void setRequirements(String requirements) {
        this.requirements = requirements;
    }
    
    public String getConstraints() {
        return constraints;
    }
    
    public void setConstraints(String constraints) {
        this.constraints = constraints;
    }
    
    public int getPriority() {
        return priority;
    }
    
    public void setPriority(int priority) {
        this.priority = priority;
    }
    
    public Instant getDeadline() {
        return deadline;
    }
    
    public void setDeadline(Instant deadline) {
        this.deadline = deadline;
    }
    
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }
    
    public String getUserId() {
        return userId;
    }
    
    public void setUserId(String userId) {
        this.userId = userId;
    }
}
