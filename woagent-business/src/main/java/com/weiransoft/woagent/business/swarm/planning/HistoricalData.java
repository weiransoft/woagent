package com.weiransoft.woagent.business.swarm.planning;

/**
 * 历史数据
 */
public class HistoricalData {

    private String workflowId;
    private long durationMs;
    private boolean successful;
    private int phaseCount;
    private int taskCount;

    // Getters and Setters
    public String getWorkflowId() { return workflowId; }
    public void setWorkflowId(String workflowId) { this.workflowId = workflowId; }
    public long getDurationMs() { return durationMs; }
    public void setDurationMs(long durationMs) { this.durationMs = durationMs; }
    public boolean isSuccessful() { return successful; }
    public void setSuccessful(boolean successful) { this.successful = successful; }
    public int getPhaseCount() { return phaseCount; }
    public void setPhaseCount(int phaseCount) { this.phaseCount = phaseCount; }
    public int getTaskCount() { return taskCount; }
    public void setTaskCount(int taskCount) { this.taskCount = taskCount; }
}
