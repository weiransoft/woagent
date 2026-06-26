package com.weiransoft.woagent.core.context;

import java.util.List;

/**
 * 历史经验库
 * 存储智能体的历史经验和学习记录
 */
public class HistoricalExperience {
    
    /**
     * 成功经验
     */
    private List<SuccessExperience> successExperiences;
    
    /**
     * 失败经验
     */
    private List<FailureExperience> failureExperiences;
    
    /**
     * 经验模式
     */
    private List<ExperiencePattern> experiencePatterns;
    
    /**
     * 经验推荐器
     */
    private ExperienceRecommender experienceRecommender;
    
    /**
     * 构造函数
     */
    public HistoricalExperience() {
    }
    
    /**
     * 获取成功经验
     */
    public List<SuccessExperience> getSuccessExperiences() {
        return successExperiences;
    }
    
    /**
     * 设置成功经验
     */
    public void setSuccessExperiences(List<SuccessExperience> successExperiences) {
        this.successExperiences = successExperiences;
    }
    
    /**
     * 获取失败经验
     */
    public List<FailureExperience> getFailureExperiences() {
        return failureExperiences;
    }
    
    /**
     * 设置失败经验
     */
    public void setFailureExperiences(List<FailureExperience> failureExperiences) {
        this.failureExperiences = failureExperiences;
    }
    
    /**
     * 获取经验模式
     */
    public List<ExperiencePattern> getExperiencePatterns() {
        return experiencePatterns;
    }
    
    /**
     * 设置经验模式
     */
    public void setExperiencePatterns(List<ExperiencePattern> experiencePatterns) {
        this.experiencePatterns = experiencePatterns;
    }
    
    /**
     * 获取经验推荐器
     */
    public ExperienceRecommender getExperienceRecommender() {
        return experienceRecommender;
    }
    
    /**
     * 设置经验推荐器
     */
    public void setExperienceRecommender(ExperienceRecommender experienceRecommender) {
        this.experienceRecommender = experienceRecommender;
    }
}
