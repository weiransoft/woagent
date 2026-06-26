package com.weiransoft.woagent.core.context;

import java.util.List;

/**
 * 任务特征
 */
public class TaskFeatures {
    
    /**
     * 任务类型
     */
    private String taskType;
    
    /**
     * 任务目标
     */
    private String taskGoal;
    
    /**
     * 任务要求
     */
    private List<String> requirements;
    
    /**
     * 任务约束
     */
    private String constraints;
    
    /**
     * 当前阶段
     */
    private String currentPhase;

    public String getTaskType() {
        return taskType;
    }

    public void setTaskType(String taskType) {
        this.taskType = taskType;
    }

    public String getTaskGoal() {
        return taskGoal;
    }

    public void setTaskGoal(String taskGoal) {
        this.taskGoal = taskGoal;
    }

    public List<String> getRequirements() {
        return requirements;
    }

    public void setRequirements(List<String> requirements) {
        this.requirements = requirements;
    }

    public String getConstraints() {
        return constraints;
    }

    public void setConstraints(String constraints) {
        this.constraints = constraints;
    }

    public String getCurrentPhase() {
        return currentPhase;
    }

    public void setCurrentPhase(String currentPhase) {
        this.currentPhase = currentPhase;
    }
}
