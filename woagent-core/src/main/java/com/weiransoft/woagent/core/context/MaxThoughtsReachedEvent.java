package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.event.BaseEvent;

/**
 * 达到最大思考次数事件
 * 当 Agent 的思考次数达到最大限制时发布
 */
public class MaxThoughtsReachedEvent extends BaseEvent {

    private String taskId;
    private int thoughtCount;
    private int maxThoughts;
    private int cycleCount;

    public MaxThoughtsReachedEvent() {
        super("thought.max.reached", "BossThoughtMonitor");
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

    public int getMaxThoughts() {
        return maxThoughts;
    }

    public void setMaxThoughts(int maxThoughts) {
        this.maxThoughts = maxThoughts;
    }

    public int getCycleCount() {
        return cycleCount;
    }

    public void setCycleCount(int cycleCount) {
        this.cycleCount = cycleCount;
    }
}
