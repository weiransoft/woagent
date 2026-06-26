package com.weiransoft.woagent.business.task.entity;

import com.weiransoft.woagent.core.collaboration.TaskStatus;
import com.weiransoft.woagent.business.task.TaskPriority;
import jakarta.persistence.*;
import java.util.List;

/**
 * 任务历史记录实体类
 * 用于记录任务的状态变化历史
 */
@Entity
@Table(name = "task_history")
public class TaskHistoryEntity {

    @Id
    @Column(name = "id", nullable = false, unique = true)
    private String id;

    @Column(name = "task_id", nullable = false)
    private String taskId;

    @Enumerated(EnumType.STRING)
    @Column(name = "old_status")
    private TaskStatus oldStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false)
    private TaskStatus newStatus;

    @Column(name = "modifier_id")
    private String modifierId;

    @Column(name = "comment", columnDefinition = "TEXT")
    private String comment;

    @Column(name = "timestamp", nullable = false)
    private long timestamp;

    @Column(name = "title")
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority")
    private TaskPriority priority;

    @ElementCollection
    @CollectionTable(name = "task_history_assignees", joinColumns = @JoinColumn(name = "history_id"))
    @Column(name = "assignee_id")
    private List<String> assignees;

    // Getters and setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    
    public String getTaskId() { return taskId; }
    public void setTaskId(String taskId) { this.taskId = taskId; }
    
    public TaskStatus getOldStatus() { return oldStatus; }
    public void setOldStatus(TaskStatus oldStatus) { this.oldStatus = oldStatus; }
    
    public TaskStatus getNewStatus() { return newStatus; }
    public void setNewStatus(TaskStatus newStatus) { this.newStatus = newStatus; }
    
    public String getModifierId() { return modifierId; }
    public void setModifierId(String modifierId) { this.modifierId = modifierId; }
    
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    
    public long getTimestamp() { return timestamp; }
    public void setTimestamp(long timestamp) { this.timestamp = timestamp; }
    
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    
    public TaskPriority getPriority() { return priority; }
    public void setPriority(TaskPriority priority) { this.priority = priority; }
    
    public List<String> getAssignees() { return assignees; }
    public void setAssignees(List<String> assignees) { this.assignees = assignees; }
}