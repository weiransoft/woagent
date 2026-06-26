package com.weiransoft.woagent.core.rules;

import java.util.List;

/**
 * 规则元数据
 * 存储规则的元信息，用于规则生成和管理
 */
public class RuleMetadata {

    /**
     * 规则ID
     */
    private String id;

    /**
     * 规则名称
     */
    private String ruleName;

    /**
     * 规则类型
     */
    private String ruleType;

    /**
     * 规则分类
     */
    private String ruleCategory;

    /**
     * 规则描述
     */
    private String description;

    /**
     * 条件定义
     */
    private String conditions;

    /**
     * 动作定义
     */
    private String actions;

    /**
     * 优先级
     */
    private Integer priority;

    /**
     * 是否启用
     */
    private Boolean enabled;

    /**
     * 触发类型
     */
    private String triggerType;

    /**
     * 场景标签
     */
    private List<String> sceneTags;

    /**
     * 适用智能体
     */
    private String applicableAgents;

    /**
     * 经验类型
     */
    private String experienceType;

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

    public List<String> getSceneTags() {
        return sceneTags;
    }

    public void setSceneTags(List<String> sceneTags) {
        this.sceneTags = sceneTags;
    }

    public String getApplicableAgents() {
        return applicableAgents;
    }

    public void setApplicableAgents(String applicableAgents) {
        this.applicableAgents = applicableAgents;
    }

    public String getExperienceType() {
        return experienceType;
    }

    public void setExperienceType(String experienceType) {
        this.experienceType = experienceType;
    }
}
