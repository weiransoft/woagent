package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 团队成员配置实体
 * 存储团队成员的模型供应商和模型配置
 */
@Entity
@Table(name = "team_member_configs", indexes = {
    @Index(name = "idx_team_member_name", columnList = "name"),
    @Index(name = "idx_team_member_role", columnList = "role")
})
public class TeamMemberConfig {

    /**
     * 团队成员配置ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 成员名称
     */
    @Column(name = "name", length = 200, nullable = false)
    private String name;

    /**
     * 角色（如 product_owner, scrum_master, architect 等）
     */
    @Column(name = "role", length = 50, nullable = false)
    private String role;

    /**
     * 模型供应商（如 glm, kimi, minimax 等）
     */
    @Column(name = "model_provider", length = 50)
    private String modelProvider;

    /**
     * 模型名称（如 glm-5, kimi-k2 等）
     */
    @Column(name = "model_name", length = 100)
    private String modelName;

    /**
     * 温度参数
     */
    @Column(name = "temperature")
    private Double temperature = 0.7;

    /**
     * 最大Token数
     */
    @Column(name = "max_tokens")
    private Integer maxTokens = 4096;

    /**
     * 系统提示词
     */
    @Column(name = "system_prompt", columnDefinition = "TEXT")
    private String systemPrompt;

    /**
     * 职责描述（JSON数组）
     */
    @Column(name = "responsibilities", columnDefinition = "TEXT")
    private String responsibilities;

    /**
     * 技能列表（JSON数组）
     */
    @Column(name = "skills", columnDefinition = "TEXT")
    private String skills;

    /**
     * 是否启用
     */
    @Column(name = "enabled")
    private boolean enabled = true;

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
     * 创建团队成员配置
     */
    public static TeamMemberConfig create(String name, String role) {
        TeamMemberConfig config = new TeamMemberConfig();
        config.setName(name);
        config.setRole(role);
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        return config;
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

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getModelProvider() {
        return modelProvider;
    }

    public void setModelProvider(String modelProvider) {
        this.modelProvider = modelProvider;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    public Integer getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(Integer maxTokens) {
        this.maxTokens = maxTokens;
    }

    public String getSystemPrompt() {
        return systemPrompt;
    }

    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
    }

    public String getResponsibilities() {
        return responsibilities;
    }

    public void setResponsibilities(String responsibilities) {
        this.responsibilities = responsibilities;
    }

    public String getSkills() {
        return skills;
    }

    public void setSkills(String skills) {
        this.skills = skills;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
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
