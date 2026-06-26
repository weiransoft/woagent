package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;
import java.util.List;

/**
 * 任务分解结果
 */
public class TaskDecomposition {

    private String parentTask;
    private TaskComplexity complexity;
    private List<SubTask> subTasks;
    private long estimatedTotalDuration;
    private Instant timestamp;

    // Getters and Setters
    public String getParentTask() { return parentTask; }
    public void setParentTask(String parentTask) { this.parentTask = parentTask; }
    public TaskComplexity getComplexity() { return complexity; }
    public void setComplexity(TaskComplexity complexity) { this.complexity = complexity; }
    public List<SubTask> getSubTasks() { return subTasks; }
    public void setSubTasks(List<SubTask> subTasks) { this.subTasks = subTasks; }
    public long getEstimatedTotalDuration() { return estimatedTotalDuration; }
    public void setEstimatedTotalDuration(long estimatedTotalDuration) { this.estimatedTotalDuration = estimatedTotalDuration; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
