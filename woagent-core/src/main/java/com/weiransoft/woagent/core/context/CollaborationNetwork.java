package com.weiransoft.woagent.core.context;

import java.util.List;
import java.util.Map;

/**
 * 协作网络
 * 存储智能体之间的协作关系和经验
 */
public class CollaborationNetwork {
    
    /**
     * 智能体节点
     */
    private List<AgentNode> agentNodes;
    
    /**
     * 协作关系
     */
    private List<CollaborationRelation> collaborationRelations;
    
    /**
     * 协作历史
     */
    private List<CollaborationHistory> collaborationHistories;
    
    /**
     * 协作模式
     */
    private List<CollaborationPattern> collaborationPatterns;
    
    /**
     * 构造函数
     */
    public CollaborationNetwork() {
    }
    
    /**
     * 获取智能体节点
     */
    public List<AgentNode> getAgentNodes() {
        return agentNodes;
    }
    
    /**
     * 设置智能体节点
     */
    public void setAgentNodes(List<AgentNode> agentNodes) {
        this.agentNodes = agentNodes;
    }
    
    /**
     * 获取协作关系
     */
    public List<CollaborationRelation> getCollaborationRelations() {
        return collaborationRelations;
    }
    
    /**
     * 设置协作关系
     */
    public void setCollaborationRelations(List<CollaborationRelation> collaborationRelations) {
        this.collaborationRelations = collaborationRelations;
    }
    
    /**
     * 获取协作历史
     */
    public List<CollaborationHistory> getCollaborationHistories() {
        return collaborationHistories;
    }
    
    /**
     * 设置协作历史
     */
    public void setCollaborationHistories(List<CollaborationHistory> collaborationHistories) {
        this.collaborationHistories = collaborationHistories;
    }
    
    /**
     * 获取协作模式
     */
    public List<CollaborationPattern> getCollaborationPatterns() {
        return collaborationPatterns;
    }
    
    /**
     * 设置协作模式
     */
    public void setCollaborationPatterns(List<CollaborationPattern> collaborationPatterns) {
        this.collaborationPatterns = collaborationPatterns;
    }
}

/**
 * 智能体节点
 */
class AgentNode {
    private String agentId;
    private String agentType;
    private Map<String, Object> capabilities;
    private Double collaborationScore;
    private Integer collaborationCount;
    
    public String getAgentId() {
        return agentId;
    }
    
    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }
    
    public String getAgentType() {
        return agentType;
    }
    
    public void setAgentType(String agentType) {
        this.agentType = agentType;
    }
    
    public Map<String, Object> getCapabilities() {
        return capabilities;
    }
    
    public void setCapabilities(Map<String, Object> capabilities) {
        this.capabilities = capabilities;
    }
    
    public Double getCollaborationScore() {
        return collaborationScore;
    }
    
    public void setCollaborationScore(Double collaborationScore) {
        this.collaborationScore = collaborationScore;
    }
    
    public Integer getCollaborationCount() {
        return collaborationCount;
    }
    
    public void setCollaborationCount(Integer collaborationCount) {
        this.collaborationCount = collaborationCount;
    }
}

/**
 * 协作关系
 */
class CollaborationRelation {
    private String id;
    private String sourceAgentId;
    private String targetAgentId;
    private String relationType;
    private Double strength;
    private Integer collaborationCount;
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getSourceAgentId() {
        return sourceAgentId;
    }
    
    public void setSourceAgentId(String sourceAgentId) {
        this.sourceAgentId = sourceAgentId;
    }
    
    public String getTargetAgentId() {
        return targetAgentId;
    }
    
    public void setTargetAgentId(String targetAgentId) {
        this.targetAgentId = targetAgentId;
    }
    
    public String getRelationType() {
        return relationType;
    }
    
    public void setRelationType(String relationType) {
        this.relationType = relationType;
    }
    
    public Double getStrength() {
        return strength;
    }
    
    public void setStrength(Double strength) {
        this.strength = strength;
    }
    
    public Integer getCollaborationCount() {
        return collaborationCount;
    }
    
    public void setCollaborationCount(Integer collaborationCount) {
        this.collaborationCount = collaborationCount;
    }
}

/**
 * 协作历史
 */
class CollaborationHistory {
    private String id;
    private String collaborationId;
    private List<String> participantIds;
    private String taskType;
    private String result;
    private Long startTime;
    private Long endTime;
    private Double effectiveness;
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getCollaborationId() {
        return collaborationId;
    }
    
    public void setCollaborationId(String collaborationId) {
        this.collaborationId = collaborationId;
    }
    
    public List<String> getParticipantIds() {
        return participantIds;
    }
    
    public void setParticipantIds(List<String> participantIds) {
        this.participantIds = participantIds;
    }
    
    public String getTaskType() {
        return taskType;
    }
    
    public void setTaskType(String taskType) {
        this.taskType = taskType;
    }
    
    public String getResult() {
        return result;
    }
    
    public void setResult(String result) {
        this.result = result;
    }
    
    public Long getStartTime() {
        return startTime;
    }
    
    public void setStartTime(Long startTime) {
        this.startTime = startTime;
    }
    
    public Long getEndTime() {
        return endTime;
    }
    
    public void setEndTime(Long endTime) {
        this.endTime = endTime;
    }
    
    public Double getEffectiveness() {
        return effectiveness;
    }
    
    public void setEffectiveness(Double effectiveness) {
        this.effectiveness = effectiveness;
    }
}

/**
 * 协作模式
 */
class CollaborationPattern {
    private String id;
    private String name;
    private String description;
    private List<String> participantTypes;
    private String strategy;
    private Double successRate;
    private Double averageTime;
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getName() {
        return name;
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public String getDescription() {
        return description;
    }
    
    public void setDescription(String description) {
        this.description = description;
    }
    
    public List<String> getParticipantTypes() {
        return participantTypes;
    }
    
    public void setParticipantTypes(List<String> participantTypes) {
        this.participantTypes = participantTypes;
    }
    
    public String getStrategy() {
        return strategy;
    }
    
    public void setStrategy(String strategy) {
        this.strategy = strategy;
    }
    
    public Double getSuccessRate() {
        return successRate;
    }
    
    public void setSuccessRate(Double successRate) {
        this.successRate = successRate;
    }
    
    public Double getAverageTime() {
        return averageTime;
    }
    
    public void setAverageTime(Double averageTime) {
        this.averageTime = averageTime;
    }
}
