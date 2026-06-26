package com.weiransoft.woagent.core.context;

import java.util.HashMap;
import java.util.Map;

/**
 * 协作指标
 */
public class CollaborationMetrics {
    
    /**
     * 有效性
     */
    private double effectiveness;
    
    /**
     * 满意度
     */
    private double satisfaction;
    
    /**
     * 消息数量
     */
    private int messageCount;
    
    /**
     * 协作数量
     */
    private int collaborationCount;
    
    public double getEffectiveness() {
        return effectiveness;
    }
    
    public void setEffectiveness(double effectiveness) {
        this.effectiveness = effectiveness;
    }
    
    public double getSatisfaction() {
        return satisfaction;
    }
    
    public void setSatisfaction(double satisfaction) {
        this.satisfaction = satisfaction;
    }
    
    public int getMessageCount() {
        return messageCount;
    }
    
    public void setMessageCount(int messageCount) {
        this.messageCount = messageCount;
    }
    
    public int getCollaborationCount() {
        return collaborationCount;
    }
    
    public void setCollaborationCount(int collaborationCount) {
        this.collaborationCount = collaborationCount;
    }
}
