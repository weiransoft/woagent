package com.weiransoft.woagent.core.context;

import java.util.Map;

/**
 * 能力模型
 * 用户和智能体的能力评估模型
 */
public class CapabilityModel {
    
    /**
     * 能力ID
     */
    private String capabilityId;
    
    /**
     * 能力名称
     */
    private String capabilityName;
    
    /**
     * 能力类型
     */
    private String capabilityType;
    
    /**
     * 能力描述
     */
    private String description;
    
    /**
     * 能力等级
     */
    private Integer level;
    
    /**
     * 能力评分
     */
    private Double score;
    
    /**
     * 能力属性
     */
    private Map<String, Object> attributes;
    
    /**
     * 评估时间
     */
    private Long assessedAt;
    
    /**
     * 评估者ID
     */
    private String assessedBy;
    
    /**
     * 构造函数
     */
    public CapabilityModel() {
    }
    
    /**
     * 获取能力ID
     */
    public String getCapabilityId() {
        return capabilityId;
    }
    
    /**
     * 设置能力ID
     */
    public void setCapabilityId(String capabilityId) {
        this.capabilityId = capabilityId;
    }
    
    /**
     * 获取能力名称
     */
    public String getCapabilityName() {
        return capabilityName;
    }
    
    /**
     * 设置能力名称
     */
    public void setCapabilityName(String capabilityName) {
        this.capabilityName = capabilityName;
    }
    
    /**
     * 获取能力类型
     */
    public String getCapabilityType() {
        return capabilityType;
    }
    
    /**
     * 设置能力类型
     */
    public void setCapabilityType(String capabilityType) {
        this.capabilityType = capabilityType;
    }
    
    /**
     * 获取能力描述
     */
    public String getDescription() {
        return description;
    }
    
    /**
     * 设置能力描述
     */
    public void setDescription(String description) {
        this.description = description;
    }
    
    /**
     * 获取能力等级
     */
    public Integer getLevel() {
        return level;
    }
    
    /**
     * 设置能力等级
     */
    public void setLevel(Integer level) {
        this.level = level;
    }
    
    /**
     * 获取能力评分
     */
    public Double getScore() {
        return score;
    }
    
    /**
     * 设置能力评分
     */
    public void setScore(Double score) {
        this.score = score;
    }
    
    /**
     * 获取能力属性
     */
    public Map<String, Object> getAttributes() {
        return attributes;
    }
    
    /**
     * 设置能力属性
     */
    public void setAttributes(Map<String, Object> attributes) {
        this.attributes = attributes;
    }
    
    /**
     * 获取评估时间
     */
    public Long getAssessedAt() {
        return assessedAt;
    }
    
    /**
     * 设置评估时间
     */
    public void setAssessedAt(Long assessedAt) {
        this.assessedAt = assessedAt;
    }
    
    /**
     * 获取评估者ID
     */
    public String getAssessedBy() {
        return assessedBy;
    }
    
    /**
     * 设置评估者ID
     */
    public void setAssessedBy(String assessedBy) {
        this.assessedBy = assessedBy;
    }
}
