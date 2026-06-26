package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 技能实体类，对应数据库 skills 表
 * 使用 JPA 注解进行 ORM 映射
 */
@Entity
@Table(name = "skills")
public class SkillEntity {
    
    @Id
    @Column(length = 36)
    private String id;
    
    @Column(name = "skill_id", length = 100, unique = true)
    private String skillId;
    
    @Column(length = 200)
    private String name;
    
    @Column(length = 50)
    private String version;
    
    @Column(columnDefinition = "TEXT")
    private String description;
    
    @Column(length = 100)
    private String author;
    
    @Column(length = 100)
    private String category;
    
    @Column(columnDefinition = "TEXT")
    private String tags;
    
    @Column(name = "risk_level", length = 20)
    private String riskLevel;
    
    @Column(length = 20)
    private String status;
    
    @Column(name = "install_path", length = 500)
    private String installPath;
    
    @Column(columnDefinition = "TEXT")
    private String config;
    
    @Column(columnDefinition = "TEXT")
    private String dependencies;
    
    @Column(columnDefinition = "TEXT")
    private String capabilities;
    
    @Column(name = "evaluation_score")
    private double evaluationScore;
    
    @Column(name = "installed_by", length = 100)
    private String installedBy;
    
    @Column(name = "installed_at")
    private LocalDateTime installedAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public SkillEntity() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSkillId() {
        return skillId;
    }

    public void setSkillId(String skillId) {
        this.skillId = skillId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getAuthor() {
        return author;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getInstallPath() {
        return installPath;
    }

    public void setInstallPath(String installPath) {
        this.installPath = installPath;
    }

    public String getConfig() {
        return config;
    }

    public void setConfig(String config) {
        this.config = config;
    }

    public String getDependencies() {
        return dependencies;
    }

    public void setDependencies(String dependencies) {
        this.dependencies = dependencies;
    }

    public String getCapabilities() {
        return capabilities;
    }

    public void setCapabilities(String capabilities) {
        this.capabilities = capabilities;
    }

    public double getEvaluationScore() {
        return evaluationScore;
    }

    public void setEvaluationScore(double evaluationScore) {
        this.evaluationScore = evaluationScore;
    }

    public String getInstalledBy() {
        return installedBy;
    }

    public void setInstalledBy(String installedBy) {
        this.installedBy = installedBy;
    }

    public LocalDateTime getInstalledAt() {
        return installedAt;
    }

    public void setInstalledAt(LocalDateTime installedAt) {
        this.installedAt = installedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
