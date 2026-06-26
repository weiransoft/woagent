package com.weiransoft.woagent.core.context;

import com.weiransoft.woagent.core.event.BaseEvent;

/**
 * Boss 干预事件
 * 当 Boss 主动干预 Agent 的思考时发布
 */
public class InterventionEvent extends BaseEvent {

    private String taskId;
    private BossThoughtMonitor.InterventionType interventionType;
    private String interventionContent;
    private int thoughtCount;

    public InterventionEvent() {
        super("thought.intervention", "BossThoughtMonitor");
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public BossThoughtMonitor.InterventionType getInterventionType() {
        return interventionType;
    }

    public void setInterventionType(BossThoughtMonitor.InterventionType interventionType) {
        this.interventionType = interventionType;
    }

    public String getInterventionContent() {
        return interventionContent;
    }

    public void setInterventionContent(String interventionContent) {
        this.interventionContent = interventionContent;
    }

    public int getThoughtCount() {
        return thoughtCount;
    }

    public void setThoughtCount(int thoughtCount) {
        this.thoughtCount = thoughtCount;
    }
}
