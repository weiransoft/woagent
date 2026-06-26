package com.weiransoft.woagent.core.context;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 协作上下文
 * 任务的协作相关信息
 */
public class CollaborationContext {
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 参与者列表
     */
    private List<String> participants;
    
    /**
     * 协作目标
     */
    private String collaborationGoal;
    
    /**
     * 协作策略
     */
    private String collaborationStrategy;
    
    /**
     * 协作历史
     */
    private List<CollaborationEvent> collaborationHistory;
    
    /**
     * 协作ID
     */
    private String collaborationId;
    
    /**
     * 协作状态
     */
    private CollaborationState collaborationState;
    
    /**
     * 协作指标
     */
    private CollaborationMetrics collaborationMetrics;
    
    public String getTaskId() {
        return taskId;
    }
    
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }
    
    public List<String> getParticipants() {
        return participants;
    }
    
    public void setParticipants(List<String> participants) {
        this.participants = participants;
    }
    
    public String getCollaborationGoal() {
        return collaborationGoal;
    }
    
    public void setCollaborationGoal(String collaborationGoal) {
        this.collaborationGoal = collaborationGoal;
    }
    
    public String getCollaborationStrategy() {
        return collaborationStrategy;
    }
    
    public void setCollaborationStrategy(String collaborationStrategy) {
        this.collaborationStrategy = collaborationStrategy;
    }
    
    public List<CollaborationEvent> getCollaborationHistory() {
        return collaborationHistory;
    }
    
    public void setCollaborationHistory(List<CollaborationEvent> collaborationHistory) {
        this.collaborationHistory = collaborationHistory;
    }
    
    public String getCollaborationId() {
        return collaborationId;
    }
    
    public void setCollaborationId(String collaborationId) {
        this.collaborationId = collaborationId;
    }
    
    public CollaborationState getCollaborationState() {
        return collaborationState;
    }
    
    public void setCollaborationState(CollaborationState collaborationState) {
        this.collaborationState = collaborationState;
    }
    
    public CollaborationMetrics getCollaborationMetrics() {
        return collaborationMetrics;
    }
    
    public void setCollaborationMetrics(CollaborationMetrics collaborationMetrics) {
        this.collaborationMetrics = collaborationMetrics;
    }
}
