package com.weiransoft.woagent.core.context;

/**
 * 协作状态
 */
public class CollaborationState {
    
    /**
     * 状态
     */
    private String status;
    
    /**
     * 进度
     */
    private int progress;
    
    /**
     * 当前阶段
     */
    private String currentPhase;

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    public String getCurrentPhase() {
        return currentPhase;
    }

    public void setCurrentPhase(String currentPhase) {
        this.currentPhase = currentPhase;
    }
}
