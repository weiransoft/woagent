package com.weiransoft.woagent.core.context;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 任务上下文
 * 单个任务的上下文信息
 * 
 * 核心功能：
 * 1. 任务定义：任务ID、类型、目标、约束、优先级、截止时间
 * 2. 任务状态：当前状态、进度、子任务状态
 * 3. 工作记忆：临时信息、中间结果、思考历史
 * 4. 协作上下文：参与者、协作策略、协作历史
 * 5. 技能上下文：相关技能、技能执行记录
 */
public class TaskContext {
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 任务定义
     */
    private TaskDefinition taskDefinition;
    
    /**
     * 任务状态
     */
    private TaskState taskState;
    
    /**
     * 工作记忆
     */
    private WorkingMemory workingMemory;
    
    /**
     * 协作上下文
     */
    private CollaborationContext collaborationContext;
    
    /**
     * 技能上下文
     */
    private SkillContext skillContext;
    
    /**
     * 上下文版本
     */
    private long version;
    
    /**
     * 最后更新时间
     */
    private Instant lastUpdatedAt;
    
    /**
     * 构造函数
     */
    public TaskContext() {
        this.version = 1;
        this.lastUpdatedAt = Instant.now();
    }
    
    /**
     * 获取任务ID
     */
    public String getTaskId() {
        return taskId;
    }
    
    /**
     * 设置任务ID
     */
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }
    
    /**
     * 获取任务定义
     */
    public TaskDefinition getTaskDefinition() {
        return taskDefinition;
    }
    
    /**
     * 设置任务定义
     */
    public void setTaskDefinition(TaskDefinition taskDefinition) {
        this.taskDefinition = taskDefinition;
    }
    
    /**
     * 获取任务状态
     */
    public TaskState getTaskState() {
        return taskState;
    }
    
    /**
     * 设置任务状态
     */
    public void setTaskState(TaskState taskState) {
        this.taskState = taskState;
    }
    
    /**
     * 获取工作记忆
     */
    public WorkingMemory getWorkingMemory() {
        return workingMemory;
    }
    
    /**
     * 设置工作记忆
     */
    public void setWorkingMemory(WorkingMemory workingMemory) {
        this.workingMemory = workingMemory;
    }
    
    /**
     * 获取协作上下文
     */
    public CollaborationContext getCollaborationContext() {
        return collaborationContext;
    }
    
    /**
     * 设置协作上下文
     */
    public void setCollaborationContext(CollaborationContext collaborationContext) {
        this.collaborationContext = collaborationContext;
    }
    
    /**
     * 获取技能上下文
     */
    public SkillContext getSkillContext() {
        return skillContext;
    }
    
    /**
     * 设置技能上下文
     */
    public void setSkillContext(SkillContext skillContext) {
        this.skillContext = skillContext;
    }
    
    /**
     * 获取上下文版本
     */
    public long getVersion() {
        return version;
    }
    
    /**
     * 设置上下文版本
     */
    public void setVersion(long version) {
        this.version = version;
    }
    
    /**
     * 获取最后更新时间
     */
    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }
    
    /**
     * 设置最后更新时间
     */
    public void setLastUpdatedAt(Instant lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }
    
    /**
     * 增加上下文版本
     */
    public void incrementVersion() {
        this.version++;
        this.lastUpdatedAt = Instant.now();
    }
    
    /**
     * 添加中间结果
     * @param result 中间结果
     */
    public void addIntermediateResult(IntermediateResult result) {
        if (this.workingMemory == null) {
            this.workingMemory = new WorkingMemory();
        }
        if (this.workingMemory.getIntermediateResults() == null) {
            this.workingMemory.setIntermediateResults(new ArrayList<>());
        }
        this.workingMemory.getIntermediateResults().add(result);
    }
    
    /**
     * 更新任务进度
     * @param progress 进度 (0-100)
     */
    public void updateTaskProgress(int progress) {
        if (this.taskState == null) {
            this.taskState = new TaskState();
        }
        this.taskState.setProgress(progress);
    }
}
