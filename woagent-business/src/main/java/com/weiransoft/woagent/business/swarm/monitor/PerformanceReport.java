package com.weiransoft.woagent.business.swarm.monitor;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 性能报告
 */
public class PerformanceReport {

    private Instant generatedAt;
    private Map<String, Double> metrics;
    private List<Alert> activeAlerts;
    private long totalTasks;
    private long completedTasks;
    private long failedTasks;
    private double avgExecutionTimeMs;

    // Getters and Setters
    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
    public Map<String, Double> getMetrics() { return metrics; }
    public void setMetrics(Map<String, Double> metrics) { this.metrics = metrics; }
    public List<Alert> getActiveAlerts() { return activeAlerts; }
    public void setActiveAlerts(List<Alert> activeAlerts) { this.activeAlerts = activeAlerts; }
    public long getTotalTasks() { return totalTasks; }
    public void setTotalTasks(long totalTasks) { this.totalTasks = totalTasks; }
    public long getCompletedTasks() { return completedTasks; }
    public void setCompletedTasks(long completedTasks) { this.completedTasks = completedTasks; }
    public long getFailedTasks() { return failedTasks; }
    public void setFailedTasks(long failedTasks) { this.failedTasks = failedTasks; }
    public double getAvgExecutionTimeMs() { return avgExecutionTimeMs; }
    public void setAvgExecutionTimeMs(double avgExecutionTimeMs) { this.avgExecutionTimeMs = avgExecutionTimeMs; }
}
