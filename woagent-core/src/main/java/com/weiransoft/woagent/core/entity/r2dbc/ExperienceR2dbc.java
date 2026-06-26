package com.weiransoft.woagent.core.entity.r2dbc;

import com.weiransoft.woagent.core.entity.Experience;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 经验 R2DBC 实体
 * 与 JPA 版 {@link Experience} 共存，提供高频写路径的响应式访问支持
 *
 * 字段名遵循 snake_case 命名（与 JPA @Column 保持一致），确保 DDL 兼容
 * 删除 JPA @PrePersist/@PreUpdate，改为 {@link #applyAuditTimestamps()} 显式调用
 */
@Table("experiences")
public class ExperienceR2dbc {

    /**
     * 经验ID（主键）
     */
    @Id
    @Column("id")
    private String id;

    /**
     * 智能体ID
     */
    @Column("agent_id")
    private String agentId;

    /**
     * 工作空间ID
     */
    @Column("workspace_id")
    private String workspaceId;

    /**
     * 经验类型：SUCCESS, FAILURE, LESSON, PATTERN, INSIGHT
     */
    @Column("experience_type")
    private String experienceType;

    /**
     * 分类标签
     */
    @Column("category")
    private String category;

    /**
     * 经验标题
     */
    @Column("title")
    private String title;

    /**
     * 经验描述
     */
    @Column("description")
    private String description;

    /**
     * 经验内容（详细内容）
     */
    @Column("content")
    private String content;

    /**
     * 上下文信息（JSON格式）
     */
    @Column("context")
    private String context;

    /**
     * 解决方案或建议
     */
    @Column("solution")
    private String solution;

    /**
     * 相关标签（JSON数组）
     */
    @Column("tags")
    private String tags;

    /**
     * 重要性评分（1-10）
     */
    @Column("importance")
    private Integer importance = 5;

    /**
     * 使用次数
     */
    @Column("usage_count")
    private Integer usageCount = 0;

    /**
     * 最后使用时间
     */
    @Column("last_used_at")
    private Instant lastUsedAt;

    /**
     * 向量嵌入（用于语义搜索）
     */
    @Column("embedding")
    private byte[] embedding;

    /**
     * 来源：TASK, CONVERSATION, FEEDBACK, MANUAL
     */
    @Column("source")
    private String source;

    /**
     * 来源ID（任务ID或会话ID）
     */
    @Column("source_id")
    private String sourceId;

    /**
     * 创建时间
     */
    @Column("created_at")
    private Instant createdAt;

    /**
     * 更新时间
     */
    @Column("updated_at")
    private Instant updatedAt;

    /**
     * 默认构造方法
     */
    public ExperienceR2dbc() {
    }

    /**
     * 从 JPA 版本转换
     * 用于双写期兼容
     *
     * @param jpa JPA 实体
     * @return R2DBC 实体
     */
    public static ExperienceR2dbc fromJpa(Experience jpa) {
        if (jpa == null) {
            return null;
        }
        ExperienceR2dbc r2dbc = new ExperienceR2dbc();
        r2dbc.setId(jpa.getId());
        r2dbc.setAgentId(jpa.getAgentId());
        r2dbc.setWorkspaceId(jpa.getWorkspaceId());
        r2dbc.setExperienceType(jpa.getExperienceType());
        r2dbc.setCategory(jpa.getCategory());
        r2dbc.setTitle(jpa.getTitle());
        r2dbc.setDescription(jpa.getDescription());
        r2dbc.setContent(jpa.getContent());
        r2dbc.setContext(jpa.getContext());
        r2dbc.setSolution(jpa.getSolution());
        r2dbc.setTags(jpa.getTags());
        r2dbc.setImportance(jpa.getImportance());
        r2dbc.setUsageCount(jpa.getUsageCount());
        r2dbc.setLastUsedAt(jpa.getLastUsedAt());
        r2dbc.setEmbedding(jpa.getEmbedding());
        r2dbc.setSource(jpa.getSource());
        r2dbc.setSourceId(jpa.getSourceId());
        r2dbc.setCreatedAt(jpa.getCreatedAt());
        r2dbc.setUpdatedAt(jpa.getUpdatedAt());
        return r2dbc;
    }

    /**
     * 转换为 JPA 版本
     * 用于读取数据后转换为上层业务对象
     *
     * @return JPA 实体
     */
    public Experience toJpa() {
        Experience jpa = new Experience();
        jpa.setId(this.id);
        jpa.setAgentId(this.agentId);
        jpa.setWorkspaceId(this.workspaceId);
        jpa.setExperienceType(this.experienceType);
        jpa.setCategory(this.category);
        jpa.setTitle(this.title);
        jpa.setDescription(this.description);
        jpa.setContent(this.content);
        jpa.setContext(this.context);
        jpa.setSolution(this.solution);
        jpa.setTags(this.tags);
        jpa.setImportance(this.importance);
        jpa.setUsageCount(this.usageCount);
        jpa.setLastUsedAt(this.lastUsedAt);
        jpa.setEmbedding(this.embedding);
        jpa.setSource(this.source);
        jpa.setSourceId(this.sourceId);
        jpa.setCreatedAt(this.createdAt);
        jpa.setUpdatedAt(this.updatedAt);
        return jpa;
    }

    /**
     * 应用审计时间戳
     * R2DBC 不支持 JPA 的 @PrePersist/@PreUpdate
     * 由 Service 层在 save 前调用
     */
    public void applyAuditTimestamps() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    // ==================== Getter / Setter ====================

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
}
