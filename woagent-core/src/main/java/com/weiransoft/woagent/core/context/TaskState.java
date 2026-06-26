package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * 任务状态
 * 任务的动态运行状态
 */
public class TaskState {
    
    /**
     * 任务ID
     */
    private String taskId;
    
    /**
     * 当前状态
     */
    private TaskStatus status;
    
    /**
     * 进度 (0-100)
     */
    private int progress;
    
    /**
     * 当前子任务状态
     */
    private SubtaskStatus subtaskStatus;
    
    /**
     * 开始时间
     */
    private Instant startTime;
    
    /**
     * 结束时间
     */
    private Instant endTime;
    
    /**
     * 最后更新时间
     */
    private Instant lastUpdatedAt;
    
    /**
     * 当前阶段
     */
    private String currentPhase;
    
    /**
     * 子任务状态列表
     */
    private List<SubtaskStatus> subtaskStatuses;
    
    public String getTaskId() {
        return taskId;
    }
    
    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }
    
    public TaskStatus getStatus() {
        return status;
    }
    
    public void setStatus(TaskStatus status) {
        this.status = status;
    }
    
    public int getProgress() {
        return progress;
    }
    
    public void setProgress(int progress) {
        this.progress = progress;
    }
    
    public SubtaskStatus getSubtaskStatus() {
        return subtaskStatus;
    }
    
    public void setSubtaskStatus(SubtaskStatus subtaskStatus) {
        this.subtaskStatus = subtaskStatus;
    }
    
    public Instant getStartTime() {
        return startTime;
    }
    
    public void setStartTime(Instant startTime) {
        this.startTime = startTime;
    }
    
    public Instant getEndTime() {
        return endTime;
    }
    
    public void setEndTime(Instant endTime) {
        this.endTime = endTime;
    }
    
    public Instant getLastUpdatedAt() {
        return lastUpdatedAt;
    }
    
    public void setLastUpdatedAt(Instant lastUpdatedAt) {
        this.lastUpdatedAt = lastUpdatedAt;
    }
    
    public String getCurrentPhase() {
        return currentPhase;
    }
    
    public void setCurrentPhase(String currentPhase) {
        this.currentPhase = currentPhase;
    }
    
    public List<SubtaskStatus> getSubtaskStatuses() {
        return subtaskStatuses;
    }
    
    public void setSubtaskStatuses(List<SubtaskStatus> subtaskStatuses) {
        this.subtaskStatuses = subtaskStatuses;
    }
}
