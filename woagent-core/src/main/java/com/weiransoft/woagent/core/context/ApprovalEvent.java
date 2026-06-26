package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.event.BaseEvent;

/**
 * Boss 批准事件
 * 当 Boss 批准 Agent 继续执行任务时发布
 */
public class ApprovalEvent extends BaseEvent {

    private String taskId;
    private String approvedBy;
    private String reason;
    private int thoughtCount;

    public ApprovalEvent() {
        super("thought.approval", "BossThoughtMonitor");
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getApprovedBy() {
        return approvedBy;
    }

    public void setApprovedBy(String approvedBy) {
        this.approvedBy = approvedBy;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public int getThoughtCount() {
        return thoughtCount;
    }

    public void setThoughtCount(int thoughtCount) {
        this.thoughtCount = thoughtCount;
    }
}
