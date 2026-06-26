package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 灵魂实体
 * 存储 AI 助手的完整人格配置
 * 
 * Soul 采用四层人格模型架构：
 * - Layer 1: CoreEssence (核心本质) - 不可变的基础特质
 * - Layer 2: PersonalityMatrix (人格矩阵) - OCEAN 五因素模型
 * - Layer 3: EmotionalState (情感状态) - 动态情感基调
 * - Layer 4: ExpressionStyle (表达风格) - 沟通方式和语言习惯
 * 
 * 复杂对象以 JSON 格式存储，支持灵活扩展
 */
@Entity
@Table(name = "souls", indexes = {
    @Index(name = "idx_souls_preset", columnList = "preset_name"),
    @Index(name = "idx_souls_active", columnList = "active"),
    @Index(name = "idx_souls_created", columnList = "created_at")
})
public class SoulEntity {

    /**
     * 灵魂唯一标识（主键）
     */
    @Id
    @Column(name = "soul_id", length = 36)
    private String soulId;

    /**
     * 预设名称（如果是从预设创建）
     */
    @Column(name = "preset_name", length = 100)
    private String presetName;

    /**
     * 预设角色
     */
    @Column(name = "preset_role", length = 100)
    private String presetRole;

    /**
     * 核心本质（JSON 格式）
     * 包含名称、本质描述、存在目的、核心信念、不可逾越边界
     */
    @Column(name = "essence", columnDefinition = "TEXT")
    private String essence;

    /**
     * 人格矩阵（JSON 格式）
     * 基于 OCEAN 五因素模型的个性特征
     */
    @Column(name = "personality", columnDefinition = "TEXT")
    private String personality;

    /**
     * 情感状态（JSON 格式）
     * 动态的情感基调
     */
    @Column(name = "emotional_state", columnDefinition = "TEXT")
    private String emotionalState;

    /**
     * 表达风格（JSON 格式）
     * 沟通方式和语言习惯
     */
    @Column(name = "expression_style", columnDefinition = "TEXT")
    private String expressionStyle;

    /**
     * BOSS 用户画像（JSON 格式）
     * 管理者定制化配置
     */
    @Column(name = "boss_profile", columnDefinition = "TEXT")
    private String bossProfile;

    /**
     * 记忆印记列表（JSON 格式）
     * 影响智能体行为和决策的重要记忆
     */
    @Column(name = "memory_imprints", columnDefinition = "TEXT")
    private String memoryImprints;

    /**
     * 行为模式列表（JSON 格式）
     * 定义智能体的自动响应模式
     */
    @Column(name = "behavioral_patterns", columnDefinition = "TEXT")
    private String behavioralPatterns;

    /**
     * 是否激活
     */
    @Column(name = "active", nullable = false)
    private boolean active = true;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * 最后更新时间
     */
    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * 创建者 ID
     */
    @Column(name = "created_by", length = 36)
    private String createdBy;

    /**
     * 工作空间 ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 描述
     */
    @Column(name = "description", length = 500)
    private String description;

    /**
     * 标签（JSON 数组）
     */
    @Column(name = "tags", columnDefinition = "TEXT")
    private String tags;

    /**
     * 默认构造方法
     */
    public SoulEntity() {
        this.active = true;
    }

    /**
     * 创建 SoulEntity 实例
     * 
     * @param soulId 灵魂 ID
     * @return SoulEntity 实例
     */
    public static SoulEntity create(String soulId) {
        SoulEntity entity = new SoulEntity();
        entity.setSoulId(soulId);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        return entity;
    }

    /**
     * 激活灵魂
     */
    public void activate() {
        this.active = true;
        this.updatedAt = Instant.now();
    }

    /**
     * 停用灵魂
     */
    public void deactivate() {
        this.active = false;
        this.updatedAt = Instant.now();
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

    public String getSoulId() {
        return soulId;
    }

    public void setSoulId(String soulId) {
        this.soulId = soulId;
    }

    public String getPresetName() {
        return presetName;
    }

    public void setPresetName(String presetName) {
        this.presetName = presetName;
    }

    public String getPresetRole() {
        return presetRole;
    }

    public void setPresetRole(String presetRole) {
        this.presetRole = presetRole;
    }

    public String getEssence() {
        return essence;
    }

    public void setEssence(String essence) {
        this.essence = essence;
    }

    public String getPersonality() {
        return personality;
    }

    public void setPersonality(String personality) {
        this.personality = personality;
    }

    public String getEmotionalState() {
        return emotionalState;
    }

    public void setEmotionalState(String emotionalState) {
        this.emotionalState = emotionalState;
    }

    public String getExpressionStyle() {
        return expressionStyle;
    }

    public void setExpressionStyle(String expressionStyle) {
        this.expressionStyle = expressionStyle;
    }

    public String getBossProfile() {
        return bossProfile;
    }

    public void setBossProfile(String bossProfile) {
        this.bossProfile = bossProfile;
    }

    public String getMemoryImprints() {
        return memoryImprints;
    }

    public void setMemoryImprints(String memoryImprints) {
        this.memoryImprints = memoryImprints;
    }

    public String getBehavioralPatterns() {
        return behavioralPatterns;
    }

    public void setBehavioralPatterns(String behavioralPatterns) {
        this.behavioralPatterns = behavioralPatterns;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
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

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }
}
