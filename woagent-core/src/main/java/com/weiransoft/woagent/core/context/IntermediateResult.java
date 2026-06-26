package com.weiransoft.woagent.core.context;

import java.time.Instant;

/**
 * 中间结果
 * 任务执行过程中的输出结果
 */
public class IntermediateResult {
    
    /**
     * 结果ID
     */
    private String resultId;
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 结果类型
     */
    private String resultType;
    
    /**
     * 结果内容
     */
    private String content;
    
    /**
     * 创建时间
     */
    private Instant createdAt;
    
    /**
     * 来源
     */
    private String source;
    
    public String getResultId() {
        return resultId;
    }
    
    public void setResultId(String resultId) {
        this.resultId = resultId;
    }
    
    public String getTaskId() {
        return taskId;
    }
    
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }
    
    public String getResultType() {
        return resultType;
    }
    
    public void setResultType(String resultType) {
        this.resultType = resultType;
    }
    
    public String getContent() {
        return content;
    }
    
    public void setContent(String content) {
        this.content = content;
    }
    
    public Instant getCreatedAt() {
        return createdAt;
    }
    
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
    
    public String getSource() {
        return source;
    }
    
    public void setSource(String source) {
        this.source = source;
    }
}
