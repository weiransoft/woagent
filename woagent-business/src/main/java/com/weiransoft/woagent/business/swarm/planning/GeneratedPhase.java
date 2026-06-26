package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * 生成的阶段
 * 表示工作流中的一个阶段
 */
public class GeneratedPhase {

    /**
     * 阶段 ID
     */
    private String phaseId;

    /**
     * 阶段名称
     */
    private String name;

    /**
     * 阶段描述
     */
    private String description;

    /**
     * 阶段顺序
     */
    private int order;

    /**
     * 估算时长（毫秒）
     */
    private long estimatedDurationMs;

    /**
     * 所需智能体类型
     */
    private List<String> requiredAgentTypes;

    /**
     * 输入要求
     */
    private List<String> inputRequirements;

    /**
     * 输出产物
     */
    private List<String> outputDeliverables;

    /**
     * 是否需要审批
     */
    private boolean requiresApproval;

    /**
     * 风险等级
     */
    private String riskLevel;

    /**
     * 创建时间
     */
    private Instant createdAt;

    public GeneratedPhase() {
        this.phaseId = UUID.randomUUID().toString();
        this.createdAt = Instant.now();
        this.requiresApproval = false;
        this.riskLevel = "low";
    }

    // Getters and Setters
    public String getPhaseId() { return phaseId; }
    public void setPhaseId(String phaseId) { this.phaseId = phaseId; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public int getOrder() { return order; }
    public void setOrder(int order) { this.order = order; }
    public long getEstimatedDurationMs() { return estimatedDurationMs; }
    public void setEstimatedDurationMs(long estimatedDurationMs) { this.estimatedDurationMs = estimatedDurationMs; }
    public List<String> getRequiredAgentTypes() { return requiredAgentTypes; }
    public void setRequiredAgentTypes(List<String> requiredAgentTypes) { this.requiredAgentTypes = requiredAgentTypes; }
    public List<String> getInputRequirements() { return inputRequirements; }
    public void setInputRequirements(List<String> inputRequirements) { this.inputRequirements = inputRequirements; }
    public List<String> getOutputDeliverables() { return outputDeliverables; }
    public void setOutputDeliverables(List<String> outputDeliverables) { this.outputDeliverables = outputDeliverables; }
    public boolean isRequiresApproval() { return requiresApproval; }
    public void setRequiresApproval(boolean requiresApproval) { this.requiresApproval = requiresApproval; }
    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
