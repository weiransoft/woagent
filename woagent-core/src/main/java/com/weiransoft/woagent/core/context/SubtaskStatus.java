package com.weiransoft.woagent.core.context;

/**
 * 子任务状态
 */
public class SubtaskStatus {
    
    /**
     * 子任务ID
     */
    private String subtaskId;
    
    /**
     * 状态
     */
    private String status;
    
    public String getSubtaskId() {
        return subtaskId;
    }
    
    public void setSubtaskId(String subtaskId) {
        this.subtaskId = subtaskId;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
}
