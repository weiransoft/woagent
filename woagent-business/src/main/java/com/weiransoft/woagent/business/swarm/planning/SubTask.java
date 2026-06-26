package com.weiransoft.woagent.business.swarm.planning;

/**
 * 子任务
 */
public class SubTask {

    private String taskId;
    private String description;
    private long estimatedDurationMs;
    private String status;

    public SubTask(String taskId, String description, long estimatedDurationMs) {
        this.taskId = taskId;
        this.description = description;
        this.estimatedDurationMs = estimatedDurationMs;
        this.status = "pending";
    }

    // Getters and Setters
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public long getEstimatedDurationMs() { return estimatedDurationMs; }
    public void setEstimatedDurationMs(long estimatedDurationMs) { this.estimatedDurationMs = estimatedDurationMs; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
