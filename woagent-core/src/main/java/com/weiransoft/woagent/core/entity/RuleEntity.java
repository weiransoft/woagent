package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 规则实体
 * 存储规则的完整信息
 */
@Entity
@Table(name = "rules", indexes = {
    @Index(name = "idx_rule_type", columnList = "rule_type"),
    @Index(name = "idx_rule_category", columnList = "rule_category"),
    @Index(name = "idx_rule_enabled", columnList = "enabled"),
    @Index(name = "idx_rule_priority", columnList = "priority"),
    @Index(name = "idx_rule_created_at", columnList = "created_at")
})
public class RuleEntity {

    /**
     * 规则ID（主键）
     */
    @Id
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 规则名称
     */
    @Column(name = "rule_name", length = 200, nullable = false)
    private String ruleName;

    /**
     * 规则类型：KNOWLEDGE_BASED, EXPERIENCE_BASED, HYBRID, CUSTOM
     */
    @Column(name = "rule_type", length = 50, nullable = false)
    private String ruleType = "CUSTOM";

    /**
     * 规则分类：DECISION, VALIDATION, TRANSFORMATION, NOTIFICATION
     */
    @Column(name = "rule_category", length = 50, nullable = false)
    private String ruleCategory = "DECISION";

    /**
     * 规则描述
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * 条件定义（JSON格式）
     */
    @Column(name = "conditions", columnDefinition = "TEXT", nullable = false)
    private String conditions;

    /**
     * 动作定义（JSON格式）
     */
    @Column(name = "actions", columnDefinition = "TEXT", nullable = false)
    private String actions;

    /**
     * 优先级（1-10，1为最高优先级）
     */
    @Column(name = "priority", nullable = false)
    private Integer priority = 5;

    /**
     * 是否启用
     */
    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    /**
     * 触发类型：MANUAL, AUTOMATIC, SCHEDULED, EVENT_DRIVEN
     */
    @Column(name = "trigger_type", length = 50, nullable = false)
    private String triggerType = "MANUAL";

    /**
     * 触发配置（JSON格式）
     */
    @Column(name = "trigger_config", columnDefinition = "TEXT")
    private String triggerConfig;

    /**
     * 关联的知识库ID列表（JSON数组）
     */
    @Column(name = "knowledge_base_ids", columnDefinition = "TEXT")
    private String knowledgeBaseIds;

    /**
     * 关联的经验类型列表（JSON数组）
     */
    @Column(name = "experience_types", columnDefinition = "TEXT")
    private String experienceTypes;

    /**
     * 执行次数
     */
    @Column(name = "execution_count")
    private Integer executionCount = 0;

    /**
     * 最后执行时间
     */
    @Column(name = "last_executed_at")
    private Instant lastExecutedAt;

    /**
     * 成功率
     */
    @Column(name = "success_rate", precision = 5)
    private Double successRate;

    /**
     * 创建者ID
     */
    @Column(name = "created_by", length = 36)
    private String createdBy;

    /**
     * 适用智能体列表（逗号分隔）
     */
    @Column(name = "applicable_agents", columnDefinition = "TEXT")
    private String applicableAgents;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * 创建规则
     */
    public static RuleEntity create(String ruleName, String ruleType, String ruleCategory) {
        RuleEntity rule = new RuleEntity();
        rule.setId(java.util.UUID.randomUUID().toString());
        rule.setRuleName(ruleName);
        rule.setRuleType(ruleType);
        rule.setRuleCategory(ruleCategory);
        rule.setCreatedAt(Instant.now());
        rule.setUpdatedAt(Instant.now());
        return rule;
    }

    /**
     * 增加执行次数
     */
    public void incrementExecutionCount() {
        this.executionCount = (this.executionCount == null ? 0 : this.executionCount) + 1;
        this.lastExecutedAt = Instant.now();
    }

    /**
     * 更新成功率
     */
    public void updateSuccessRate(boolean success) {
        int totalExecutions = (this.executionCount == null ? 0 : this.executionCount);
        if (totalExecutions > 0) {
            double currentSuccessRate = (this.successRate == null ? 0.0 : this.successRate);
            double newSuccessRate = (currentSuccessRate * (totalExecutions - 1) + (success ? 1.0 : 0.0)) / totalExecutions;
            this.successRate = Math.round(newSuccessRate * 100.0) / 100.0;
        }
    }

    @PrePersist
    protected void onPersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRuleName() {
        return ruleName;
    }

    public void setRuleName(String ruleName) {
        this.ruleName = ruleName;
    }

    public String getRuleType() {
        return ruleType;
    }

    public void setRuleType(String ruleType) {
        this.ruleType = ruleType;
    }

    public String getRuleCategory() {
        return ruleCategory;
    }

    public void setRuleCategory(String ruleCategory) {
        this.ruleCategory = ruleCategory;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getConditions() {
        return conditions;
    }

    public void setConditions(String conditions) {
        this.conditions = conditions;
    }

    public String getActions() {
        return actions;
    }

    public void setActions(String actions) {
        this.actions = actions;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public String getTriggerType() {
        return triggerType;
    }

    public void setTriggerType(String triggerType) {
        this.triggerType = triggerType;
    }

    public String getTriggerConfig() {
        return triggerConfig;
    }

    public void setTriggerConfig(String triggerConfig) {
        this.triggerConfig = triggerConfig;
    }

    public String getKnowledgeBaseIds() {
        return knowledgeBaseIds;
    }

    public void setKnowledgeBaseIds(String knowledgeBaseIds) {
        this.knowledgeBaseIds = knowledgeBaseIds;
    }

    public String getExperienceTypes() {
        return experienceTypes;
    }

    public void setExperienceTypes(String experienceTypes) {
        this.experienceTypes = experienceTypes;
    }

    public String getApplicableAgents() {
        return applicableAgents;
    }

    public void setApplicableAgents(String applicableAgents) {
        this.applicableAgents = applicableAgents;
    }

    public Integer getExecutionCount() {
        return executionCount;
    }

    public void setExecutionCount(Integer executionCount) {
        this.executionCount = executionCount;
    }

    public Instant getLastExecutedAt() {
        return lastExecutedAt;
    }

    public void setLastExecutedAt(Instant lastExecutedAt) {
        this.lastExecutedAt = lastExecutedAt;
    }

    public Double getSuccessRate() {
        return successRate;
    }

    public void setSuccessRate(Double successRate) {
        this.successRate = successRate;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
