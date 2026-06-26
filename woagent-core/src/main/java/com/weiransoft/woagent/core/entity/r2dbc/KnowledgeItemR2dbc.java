package com.weiransoft.woagent.core.entity.r2dbc;

import com.weiransoft.woagent.core.entity.KnowledgeItem;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 知识项 R2DBC 实体
 * 与 JPA 版 {@link KnowledgeItem} 共存，提供高频写路径的响应式访问支持
 *
 * 字段名遵循 snake_case 命名（与 JPA @Column 保持一致），确保 DDL 兼容
 * 删除 JPA @PrePersist/@PreUpdate，改为 {@link #applyAuditTimestamps()} 显式调用
 */
@Table("knowledge_items")
public class KnowledgeItemR2dbc {

    /**
     * 知识项ID（主键）
     */
    @Id
    @Column("id")
    private String id;

    /**
     * 工作空间ID
     */
    @Column("workspace_id")
    private String workspaceId;

    /**
     * 标题
     */
    @Column("title")
    private String title;

    /**
     * 内容
     */
    @Column("content")
    private String content;

    /**
     * 知识类型：GENERAL, INDUSTRY, ENTERPRISE, GROUP, TASK
     */
    @Column("knowledge_type")
    private String knowledgeType = "GENERAL";

    /**
     * 分类
     */
    @Column("category")
    private String category;

    /**
     * 标签（JSON数组）
     */
    @Column("tags")
    private String tags;

    /**
     * 来源：MANUAL, WEB, DOCUMENT, CONVERSATION, EXPERIENCE
     */
    @Column("source")
    private String source;

    /**
     * 来源URL或路径
     */
    @Column("source_url")
    private String sourceUrl;

    /**
     * 来源ID
     */
    @Column("source_id")
    private String sourceId;

    /**
     * 用途：CONTEXT, REFERENCE, TRAINING, SEARCH
     */
    @Column("purpose")
    private String purpose;

    /**
     * 向量嵌入（用于语义搜索）
     */
    @Column("embedding")
    private byte[] embedding;

    /**
     * 访问次数
     */
    @Column("access_count")
    private Integer accessCount = 0;

    /**
     * 最后访问时间
     */
    @Column("last_accessed_at")
    private Instant lastAccessedAt;

    /**
     * 有效期至
     */
    @Column("expires_at")
    private Instant expiresAt;

    /**
     * 元数据（JSON格式）
     */
    @Column("metadata")
    private String metadata;

    /**
     * 创建者ID
     */
    @Column("created_by")
    private String createdBy;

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
    public KnowledgeItemR2dbc() {
    }

    /**
     * 从 JPA 版本转换
     * 用于双写期兼容
     *
     * @param jpa JPA 实体
     * @return R2DBC 实体
     */
    public static KnowledgeItemR2dbc fromJpa(KnowledgeItem jpa) {
        if (jpa == null) {
            return null;
        }
        KnowledgeItemR2dbc r2dbc = new KnowledgeItemR2dbc();
        r2dbc.setId(jpa.getId());
        r2dbc.setWorkspaceId(jpa.getWorkspaceId());
        r2dbc.setTitle(jpa.getTitle());
        r2dbc.setContent(jpa.getContent());
        r2dbc.setKnowledgeType(jpa.getKnowledgeType());
        r2dbc.setCategory(jpa.getCategory());
        r2dbc.setTags(jpa.getTags());
        r2dbc.setSource(jpa.getSource());
        r2dbc.setSourceUrl(jpa.getSourceUrl());
        r2dbc.setSourceId(jpa.getSourceId());
        r2dbc.setPurpose(jpa.getPurpose());
        r2dbc.setEmbedding(jpa.getEmbedding());
        r2dbc.setAccessCount(jpa.getAccessCount());
        r2dbc.setLastAccessedAt(jpa.getLastAccessedAt());
        r2dbc.setExpiresAt(jpa.getExpiresAt());
        r2dbc.setMetadata(jpa.getMetadata());
        r2dbc.setCreatedBy(jpa.getCreatedBy());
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
    public KnowledgeItem toJpa() {
        KnowledgeItem jpa = new KnowledgeItem();
        jpa.setId(this.id);
        jpa.setWorkspaceId(this.workspaceId);
        jpa.setTitle(this.title);
        jpa.setContent(this.content);
        jpa.setKnowledgeType(this.knowledgeType);
        jpa.setCategory(this.category);
        jpa.setTags(this.tags);
        jpa.setSource(this.source);
        jpa.setSourceUrl(this.sourceUrl);
        jpa.setSourceId(this.sourceId);
        jpa.setPurpose(this.purpose);
        jpa.setEmbedding(this.embedding);
        jpa.setAccessCount(this.accessCount);
        jpa.setLastAccessedAt(this.lastAccessedAt);
        jpa.setExpiresAt(this.expiresAt);
        jpa.setMetadata(this.metadata);
        jpa.setCreatedBy(this.createdBy);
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

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getKnowledgeType() {
        return knowledgeType;
    }

    public void setKnowledgeType(String knowledgeType) {
        this.knowledgeType = knowledgeType;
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

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getSourceUrl() {
        return sourceUrl;
    }

    public void setSourceUrl(String sourceUrl) {
        this.sourceUrl = sourceUrl;
    }

    public String getSourceId() {
        return sourceId;
    }

    public void setSourceId(String sourceId) {
        this.sourceId = sourceId;
    }

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public byte[] getEmbedding() {
        return embedding;
    }

    public void setEmbedding(byte[] embedding) {
        this.embedding = embedding;
    }

    public Integer getAccessCount() {
        return accessCount;
    }

    public void setAccessCount(Integer accessCount) {
        this.accessCount = accessCount;
    }

    public Instant getLastAccessedAt() {
        return lastAccessedAt;
    }

    public void setLastAccessedAt(Instant lastAccessedAt) {
        this.lastAccessedAt = lastAccessedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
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
