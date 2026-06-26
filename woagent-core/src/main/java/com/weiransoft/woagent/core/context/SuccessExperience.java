package com.weiransoft.woagent.core.context;

import java.time.Instant;
import java.util.List;

/**
 * 成功经验
 */
public class SuccessExperience {
    
    /**
     * 经验ID
     */
    private String id;
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 描述
     */
    private String description;
    
    /**
     * 解决方案
     */
    private String solution;
    
    /**
     * 标签
     */
    private List<String> tags;
    
    /**
     * 重要性
     */
    private Integer importance;
    
    /**
     * 创建时间
     */
    private Instant createdAt;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }
    
    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSolution() {
        return solution;
    }

    public void setSolution(String solution) {
        this.solution = solution;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }
    
    public Integer getImportance() {
        return importance;
    }

    public void setImportance(Integer importance) {
        this.importance = importance;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
