package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 知识项实体
 * 存储知识库中的知识项
 */
@Entity
@Table(name = "knowledge_items", indexes = {
    @Index(name = "idx_knowledge_workspace", columnList = "workspace_id"),
    @Index(name = "idx_knowledge_type", columnList = "knowledge_type"),
    @Index(name = "idx_knowledge_category", columnList = "category"),
    @Index(name = "idx_knowledge_created", columnList = "created_at")
})
public class KnowledgeItem {

    /**
     * 知识项ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 工作空间ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 标题
     */
    @Column(name = "title", length = 500, nullable = false)
    private String title;

    /**
     * 内容
     */
    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    /**
     * 知识类型：GENERAL, INDUSTRY, ENTERPRISE, GROUP, TASK
     */
    @Column(name = "knowledge_type", length = 20, nullable = false)
    private String knowledgeType = "GENERAL";

    /**
     * 分类
     */
    @Column(name = "category", length = 100)
    private String category;

    /**
     * 标签（JSON数组）
     */
    @Column(name = "tags", columnDefinition = "TEXT")
    private String tags;

    /**
     * 来源：MANUAL, WEB, DOCUMENT, CONVERSATION, EXPERIENCE
     */
    @Column(name = "source", length = 20)
    private String source;

    /**
     * 来源URL或路径
     */
    @Column(name = "source_url", length = 512)
    private String sourceUrl;

    /**
     * 来源ID
     */
    @Column(name = "source_id", length = 36)
    private String sourceId;

    /**
     * 用途：CONTEXT, REFERENCE, TRAINING, SEARCH
     */
    @Column(name = "purpose", length = 50)
    private String purpose;

    /**
     * 向量嵌入（用于语义搜索）
     */
    @Column(name = "embedding", columnDefinition = "BLOB")
    private byte[] embedding;

    /**
     * 访问次数
     */
    @Column(name = "access_count")
    private Integer accessCount = 0;

    /**
     * 最后访问时间
     */
    @Column(name = "last_accessed_at")
    private Instant lastAccessedAt;

    /**
     * 有效期至
     */
    @Column(name = "expires_at")
    private Instant expiresAt;

    /**
     * 元数据（JSON格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    /**
     * 创建者ID
     */
    @Column(name = "created_by", length = 36)
    private String createdBy;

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
     * 创建知识项
     */
    public static KnowledgeItem create(String title, String content, String type, String category) {
        KnowledgeItem item = new KnowledgeItem();
        item.setTitle(title);
        item.setContent(content);
        item.setKnowledgeType(type);
        item.setCategory(category);
        item.setCreatedAt(Instant.now());
        item.setUpdatedAt(Instant.now());
        return item;
    }

    /**
     * 增加访问次数
     */
    public void incrementAccess() {
        this.accessCount = (this.accessCount == null ? 0 : this.accessCount) + 1;
        this.lastAccessedAt = Instant.now();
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

    /**
     * 设置描述
     * @param description 描述
     */
    public void setDescription(String description) {
        this.content = description;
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

    /**
     * 获取文本内容
     * @return 文本内容
     */
    public String getText() {
        return content;
    }
}
