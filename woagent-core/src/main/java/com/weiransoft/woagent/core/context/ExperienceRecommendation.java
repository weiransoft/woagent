package com.weiransoft.woagent.core.context;

/**
 * 经验推荐
 */
public class ExperienceRecommendation {
    
    /**
     * 经验ID
     */
    private String experienceId;
    
    /**
     * 经验类型
     */
    private String experienceType;
    
    /**
     * 描述
     */
    private String description;
    
    /**
     * 解决方案
     */
    private String solution;
    
    /**
     * 教训
     */
    private String lessonsLearned;
    
    /**
     * 相关性
     */
    private double relevance;
    
    /**
     * 重要性
     */
    private double importance;
    
    /**
     * 评分
     */
    private double score;

    public String getExperienceId() {
        return experienceId;
    }

    public void setExperienceId(String experienceId) {
        this.experienceId = experienceId;
    }

    public String getExperienceType() {
        return experienceType;
    }

    public void setExperienceType(String experienceType) {
        this.experienceType = experienceType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getSolution() {
        return solution;
    }

    public void setSolution(String solution) {
        this.solution = solution;
    }

    public String getLessonsLearned() {
        return lessonsLearned;
    }

    public void setLessonsLearned(String lessonsLearned) {
        this.lessonsLearned = lessonsLearned;
    }

    public double getRelevance() {
        return relevance;
    }

    public void setRelevance(double relevance) {
        this.relevance = relevance;
    }

    public double getImportance() {
        return importance;
    }

    public void setImportance(double importance) {
        this.importance = importance;
    }

    public double getScore() {
        return score;
    }

    public void setScore(double score) {
        this.score = score;
    }
}
