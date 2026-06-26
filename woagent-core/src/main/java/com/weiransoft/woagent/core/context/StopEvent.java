package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.event.BaseEvent;

/**
 * 停止事件
 * 当 Boss 停止任务执行时发布
 */
public class StopEvent extends BaseEvent {

    private String taskId;
    private String stoppedBy;
    private String reason;
    private int thoughtCount;

    public StopEvent() {
        super("thought.stop", "BossThoughtMonitor");
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getStoppedBy() {
        return stoppedBy;
    }

    public void setStoppedBy(String stoppedBy) {
        this.stoppedBy = stoppedBy;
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
