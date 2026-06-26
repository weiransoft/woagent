package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.event.BaseEvent;

/**
 * 继续执行事件
 * 当 Boss 批准 Agent 继续执行任务时发布
 */
public class ContinueEvent extends BaseEvent {

    private String taskId;
    private int thoughtCount;

    public ContinueEvent() {
        super("thought.continue", "BossThoughtMonitor");
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public int getThoughtCount() {
        return thoughtCount;
    }

    public void setThoughtCount(int thoughtCount) {
        this.thoughtCount = thoughtCount;
    }
}
