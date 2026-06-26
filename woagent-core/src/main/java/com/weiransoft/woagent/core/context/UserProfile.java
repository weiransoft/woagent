package com.weiransoft.woagent.core.context;

import java.util.Map;

/**
 * 用户画像
 * 包含用户的基本信息、偏好、行为模式等
 */
public class UserProfile {
    
    /**
     * 用户ID
     */
    private String userId;
    
    /**
     * 基本信息
     */
    private BasicInfo basicInfo;
    
    /**
     * 偏好设置
     */
    private PreferenceSettings preferenceSettings;
    
    /**
     * 行为模式
     */
    private BehaviorPatterns behaviorPatterns;
    
    /**
     * 交互历史摘要
     */
    private InteractionHistorySummary interactionHistorySummary;
    
    /**
     * 能力评估
     */
    private CapabilityAssessment capabilityAssessment;
    
    /**
     * 构造函数
     */
    public UserProfile() {
    }
    
    /**
     * 获取用户ID
     */
    public String getUserId() {
        return userId;
    }
    
    /**
     * 设置用户ID
     */
    public void setUserId(String userId) {
        this.userId = userId;
    }
    
    /**
     * 获取基本信息
     */
    public BasicInfo getBasicInfo() {
        return basicInfo;
    }
    
    /**
     * 设置基本信息
     */
    public void setBasicInfo(BasicInfo basicInfo) {
        this.basicInfo = basicInfo;
    }
    
    /**
     * 获取偏好设置
     */
    public PreferenceSettings getPreferenceSettings() {
        return preferenceSettings;
    }
    
    /**
     * 设置偏好设置
     */
    public void setPreferenceSettings(PreferenceSettings preferenceSettings) {
        this.preferenceSettings = preferenceSettings;
    }
    
    /**
     * 获取行为模式
     */
    public BehaviorPatterns getBehaviorPatterns() {
        return behaviorPatterns;
    }
    
    /**
     * 设置行为模式
     */
    public void setBehaviorPatterns(BehaviorPatterns behaviorPatterns) {
        this.behaviorPatterns = behaviorPatterns;
    }
    
    /**
     * 获取交互历史摘要
     */
    public InteractionHistorySummary getInteractionHistorySummary() {
        return interactionHistorySummary;
    }
    
    /**
     * 设置交互历史摘要
     */
    public void setInteractionHistorySummary(InteractionHistorySummary interactionHistorySummary) {
        this.interactionHistorySummary = interactionHistorySummary;
    }
    
    /**
     * 获取能力评估
     */
    public CapabilityAssessment getCapabilityAssessment() {
        return capabilityAssessment;
    }
    
    /**
     * 设置能力评估
     */
    public void setCapabilityAssessment(CapabilityAssessment capabilityAssessment) {
        this.capabilityAssessment = capabilityAssessment;
    }
}

/**
 * 基本信息
 */
class BasicInfo {
    private String name;
    private String email;
    private String organization;
    private String role;
    
    public String getName() {
        return name;
    }
    
    public void setName(String name) {
        this.name = name;
    }
    
    public String getEmail() {
        return email;
    }
    
    public void setEmail(String email) {
        this.email = email;
    }
    
    public String getOrganization() {
        return organization;
    }
    
    public void setOrganization(String organization) {
        this.organization = organization;
    }
    
    public String getRole() {
        return role;
    }
    
    public void setRole(String role) {
        this.role = role;
    }
}

/**
 * 偏好设置
 */
class PreferenceSettings {
    private Map<String, Object> preferences;
    
    public Map<String, Object> getPreferences() {
        return preferences;
    }
    
    public void setPreferences(Map<String, Object> preferences) {
        this.preferences = preferences;
    }
}

/**
 * 行为模式
 */
class BehaviorPatterns {
    private Map<String, Object> patterns;
    
    public Map<String, Object> getPatterns() {
        return patterns;
    }
    
    public void setPatterns(Map<String, Object> patterns) {
        this.patterns = patterns;
    }
}

/**
 * 交互历史摘要
 */
class InteractionHistorySummary {
    private int totalInteractions;
    private int successfulTasks;
    private int failedTasks;
    private Map<String, Object> summary;
    
    public int getTotalInteractions() {
        return totalInteractions;
    }
    
    public void setTotalInteractions(int totalInteractions) {
        this.totalInteractions = totalInteractions;
    }
    
    public int getSuccessfulTasks() {
        return successfulTasks;
    }
    
    public void setSuccessfulTasks(int successfulTasks) {
        this.successfulTasks = successfulTasks;
    }
    
    public int getFailedTasks() {
        return failedTasks;
    }
    
    public void setFailedTasks(int failedTasks) {
        this.failedTasks = failedTasks;
    }
    
    public Map<String, Object> getSummary() {
        return summary;
    }
    
    public void setSummary(Map<String, Object> summary) {
        this.summary = summary;
    }
}

/**
 * 能力评估
 */
class CapabilityAssessment {
    private Map<String, Object> capabilities;
    private Map<String, Double> scores;
    
    public Map<String, Object> getCapabilities() {
        return capabilities;
    }
    
    public void setCapabilities(Map<String, Object> capabilities) {
        this.capabilities = capabilities;
    }
    
    public Map<String, Double> getScores() {
        return scores;
    }
    
    public void setScores(Map<String, Double> scores) {
        this.scores = scores;
    }
}
