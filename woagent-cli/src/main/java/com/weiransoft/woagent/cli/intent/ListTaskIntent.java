package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.ServiceBridge;
import reactor.core.publisher.Mono;

/**
 * 列出任务意图
 *
 * @since 1.0.0
 */
public class ListTaskIntent extends Intent {

    private int limit = 10;
    private String status;
    private String assignee;

    @Override
    public String getIntentName() {
        return "list_task";
    }

    @Override
    public Mono<Object> execute(ServiceBridge bridge) {
        if (assignee != null && !assignee.isEmpty()) {
            return bridge.getTaskBridge().listAgentTasks(assignee, limit).map(r -> (Object) r);
        }
        return bridge.getTaskBridge().listTasks(limit).map(r -> (Object) r);
    }

    public int getLimit() {
        return limit;
    }

    public void setLimit(int limit) {
        this.limit = limit;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAssignee() {
        return assignee;
    }

    public void setAssignee(String assignee) {
        this.assignee = assignee;
    }
}
