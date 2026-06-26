package com.weiransoft.woagent.core.context;

import java.util.List;

/**
 * 经验模式
 */
public class ExperiencePattern {
    
    /**
     * 模式ID
     */
    private String id;
    
    /**
     * 模式名称
     */
    private String name;
    
    /**
     * 描述
     */
    private String description;
    
    /**
     * 任务类型列表
     */
    private List<String> taskTypes;
    
    /**
     * 成功率
     */
    private Double successRate;
    
    /**
     * 平均耗时
     */
    private Double averageTime;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public List<String> getTaskTypes() {
        return taskTypes;
    }

    public void setTaskTypes(List<String> taskTypes) {
        this.taskTypes = taskTypes;
    }

    public Double getSuccessRate() {
        return successRate;
    }

    public void setSuccessRate(Double successRate) {
        this.successRate = successRate;
    }

    public Double getAverageTime() {
        return averageTime;
    }

    public void setAverageTime(Double averageTime) {
        this.averageTime = averageTime;
    }
}
