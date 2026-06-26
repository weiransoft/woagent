package com.weiransoft.woagent.business.swarm.planning;

/**
 * 调整动作
 */
public class AdjustmentAction {

    private String type;
    private String description;

    public AdjustmentAction(String type, String description) {
        this.type = type;
        this.description = description;
    }

    // Getters and Setters
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
}
