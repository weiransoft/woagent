package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 调整上下文
 */
public class AdjustmentContext {

    private String currentPhaseId;
    private double progress;
    private List<String> completedTasks;
    private List<String> pendingTasks;
    private Map<String, Object> metrics;
    private Instant requestedAt;

    // Getters and Setters
    public String getCurrentPhaseId() { return currentPhaseId; }
    public void setCurrentPhaseId(String currentPhaseId) { this.currentPhaseId = currentPhaseId; }
    public double getProgress() { return progress; }
    public void setProgress(double progress) { this.progress = progress; }
    public List<String> getCompletedTasks() { return completedTasks; }
    public void setCompletedTasks(List<String> completedTasks) { this.completedTasks = completedTasks; }
    public List<String> getPendingTasks() { return pendingTasks; }
    public void setPendingTasks(List<String> pendingTasks) { this.pendingTasks = pendingTasks; }
    public Map<String, Object> getMetrics() { return metrics; }
    public void setMetrics(Map<String, Object> metrics) { this.metrics = metrics; }
    public Instant getRequestedAt() { return requestedAt; }
    public void setRequestedAt(Instant requestedAt) { this.requestedAt = requestedAt; }
}
