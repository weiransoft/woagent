package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 经验实体
 * 存储智能体的经验和学习记录
 */
@Entity
@Table(name = "experiences", indexes = {
    @Index(name = "idx_exp_agent", columnList = "agent_id"),
    @Index(name = "idx_exp_type", columnList = "experience_type"),
    @Index(name = "idx_exp_category", columnList = "category"),
    @Index(name = "idx_exp_created", columnList = "created_at")
})
public class Experience {

    /**
     * 经验ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 智能体ID
     */
    @Column(name = "agent_id", length = 36)
    private String agentId;

    /**
     * 工作空间ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 经验类型：SUCCESS, FAILURE, LESSON, PATTERN, INSIGHT
     */
    @Column(name = "experience_type", length = 20, nullable = false)
    private String experienceType;

    /**
     * 分类标签
     */
    @Column(name = "category", length = 100)
    private String category;

    /**
     * 经验标题
     */
    @Column(name = "title", length = 500)
    private String title;

    /**
     * 经验描述
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * 经验内容（详细内容）
     */
    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    /**
     * 上下文信息（JSON格式）
     */
    @Column(name = "context", columnDefinition = "TEXT")
    private String context;

    /**
     * 解决方案或建议
     */
    @Column(name = "solution", columnDefinition = "TEXT")
    private String solution;

    /**
     * 相关标签（JSON数组）
     */
    @Column(name = "tags", columnDefinition = "TEXT")
    private String tags;

    /**
     * 重要性评分（1-10）
     */
    @Column(name = "importance")
    private Integer importance = 5;

    /**
     * 使用次数
     */
    @Column(name = "usage_count")
    private Integer usageCount = 0;

    /**
     * 最后使用时间
     */
    @Column(name = "last_used_at")
    private Instant lastUsedAt;

    /**
     * 向量嵌入（用于语义搜索）
     */
    @Column(name = "embedding", columnDefinition = "BLOB")
    private byte[] embedding;

    /**
     * 来源：TASK, CONVERSATION, FEEDBACK, MANUAL
     */
    @Column(name = "source", length = 20)
    private String source;

    /**
     * 来源ID（任务ID或会话ID）
     */
    @Column(name = "source_id", length = 36)
    private String sourceId;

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
     * 创建成功经验
     */
    public static Experience createSuccess(String agentId, String title, String description, String solution) {
        Experience exp = new Experience();
        exp.setAgentId(agentId);
        exp.setExperienceType("SUCCESS");
        exp.setTitle(title);
        exp.setDescription(description);
        exp.setSolution(solution);
        exp.setSource("MANUAL");
        exp.setImportance(7);
        exp.setCreatedAt(Instant.now());
        exp.setUpdatedAt(Instant.now());
        return exp;
    }

    /**
     * 创建失败经验
     */
    public static Experience createFailure(String agentId, String title, String description, String context) {
        Experience exp = new Experience();
        exp.setAgentId(agentId);
        exp.setExperienceType("FAILURE");
        exp.setTitle(title);
        exp.setDescription(description);
        exp.setContext(context);
        exp.setSource("TASK");
        exp.setImportance(8);
        exp.setCreatedAt(Instant.now());
        exp.setUpdatedAt(Instant.now());
        return exp;
    }

    /**
     * 增加使用次数
     */
    public void incrementUsage() {
        this.usageCount = (this.usageCount == null ? 0 : this.usageCount) + 1;
        this.lastUsedAt = Instant.now();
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
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getExperienceType() {
        return experienceType;
    }

    public void setExperienceType(String experienceType) {
        this.experienceType = experienceType;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getContext() {
        return context;
    }

    public void setContext(String context) {
        this.context = context;
    }

    public String getSolution() {
        return solution;
    }

    public void setSolution(String solution) {
        this.solution = solution;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public Integer getImportance() {
        return importance;
    }

    public void setImportance(Integer importance) {
        this.importance = importance;
    }

    public Integer getUsageCount() {
        return usageCount;
    }

    public void setUsageCount(Integer usageCount) {
        this.usageCount = usageCount;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    public void setLastUsedAt(Instant lastUsedAt) {
        this.lastUsedAt = lastUsedAt;
    }

    public byte[] getEmbedding() {
        return embedding;
    }

    public void setEmbedding(byte[] embedding) {
        this.embedding = embedding;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getSourceId() {
        return sourceId;
    }

    public void setSourceId(String sourceId) {
        this.sourceId = sourceId;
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
    
    /**
     * 获取文本内容
     * @return 文本内容
     */
    public String getText() {
        return content;
    }
}
