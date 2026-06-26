package com.weiransoft.woagent.core.context;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 工作记忆
 * 任务的临时信息和中间结果
 */
public class WorkingMemory {
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 临时信息
     */
    private List<IntermediateResult> intermediateResults;
    
    /**
     * 思考历史
     */
    private List<ThoughtRecord> thoughtHistory;
    
    /**
     * 最后更新时间
     */
    private Instant lastUpdatedAt;
    
    /**
     * 临时数据
     */
    private Map<String, Object> temporaryData;
    
    /**
     * 上下文窗口
     */
    private Map<String, Object> contextWindow;
    
    public String getTaskId() {
        return taskId;
    }
    
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }
    
    public List<IntermediateResult> getIntermediateResults() {
        return intermediateResults;
    }
    
    public void setIntermediateResults(List<IntermediateResult> intermediateResults) {
        this.intermediateResults = intermediateResults;
    }
    
    public List<ThoughtRecord> getThoughtHistory() {
        return thoughtHistory;
    }
    
    public void setThoughtHistory(List<ThoughtRecord> thoughtHistory) {
        this.thoughtHistory = thoughtHistory;
    }
    
    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }
    
    public void setLastUpdatedAt(Instant lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }
    
    public Map<String, Object> getTemporaryData() {
        return temporaryData;
    }
    
    public void setTemporaryData(Map<String, Object> temporaryData) {
        this.temporaryData = temporaryData;
    }
    
    public Map<String, Object> getContextWindow() {
        return contextWindow;
    }
    
    public void setContextWindow(Map<String, Object> contextWindow) {
        this.contextWindow = contextWindow;
    }
}
