package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;
import java.util.List;

/**
 * 工作流调整
 */
public class WorkflowAdjustment {

    private String workflowId;
    private String reason;
    private List<AdjustmentAction> actions;
    private Instant timestamp;

    // Getters and Setters
    public String getWorkflowId() { return workflowId; }
    public void setWorkflowId(String workflowId) { this.workflowId = workflowId; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public List<AdjustmentAction> getActions() { return actions; }
    public void setActions(List<AdjustmentAction> actions) { this.actions = actions; }
    public Instant getTimestamp() { return timestamp; }
    public void setTimestamp(Instant timestamp) { this.timestamp = timestamp; }
}
