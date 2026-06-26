package com.weiransoft.woagent.core.entity.r2dbc;

import com.weiransoft.woagent.core.entity.Memory;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 记忆 R2DBC 实体
 * 与 JPA 版 {@link Memory} 共存，提供高频写路径的响应式访问支持
 * 
 * 字段名遵循 snake_case 命名（与 JPA @Column 保持一致），确保 DDL 兼容
 */
@Table("memories")
public class MemoryEntityR2dbc {

    /**
     * 记忆ID（主键）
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
     * 会话ID
     */
    @Column("conversation_id")
    private String conversationId;

    /**
     * 记忆类型：EPISODIC, SEMANTIC, PROCEDURAL, WORKING
     */
    @Column("memory_type")
    private String memoryType = "EPISODIC";

    /**
     * 记忆内容
     */
    @Column("content")
    private String content;

    /**
     * 摘要
     */
    @Column("summary")
    private String summary;

    /**
     * 上下文信息（JSON格式）
     */
    @Column("context")
    private String context;

    /**
     * 关键词（JSON数组）
     */
    @Column("keywords")
    private String keywords;

    /**
     * 情感标签
     */
    @Column("emotion")
    private String emotion;

    /**
     * 重要性评分（1-10）
     */
    @Column("importance")
    private Integer importance = 5;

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
     * 衰减因子
     */
    @Column("decay_factor")
    private Double decayFactor = 1.0;

    /**
     * 向量嵌入字节流（BLOB），统一通过 R2dbcRepository.save() 标准写入，由驱动层处理字节流映射
     */
    @Column("embedding")
    private byte[] embedding;

    /**
     * 来源：CONVERSATION, TASK, FEEDBACK, MANUAL
     */
    @Column("source")
    private String source;

    /**
     * 来源ID
     */
    @Column("source_id")
    private String sourceId;

    /**
     * 关联记忆ID列表（JSON数组）
     */
    @Column("related_memories")
    private String relatedMemories;

    /**
     * 元数据（JSON 格式）
     */
    @Column("metadata")
    private String metadata;

    /**
     * 知识分类级别
     */
    @Column("classification")
    private String classification;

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
    public MemoryEntityR2dbc() {
    }

    /**
     * 从 JPA 版本转换
     * 用于双写期兼容
     *
     * @param jpa JPA 实体
     * @return R2DBC 实体
     */
    public static MemoryEntityR2dbc fromJpa(Memory jpa) {
        if (jpa == null) {
            return null;
        }
        MemoryEntityR2dbc r2dbc = new MemoryEntityR2dbc();
        r2dbc.setId(jpa.getId());
        r2dbc.setAgentId(jpa.getAgentId());
        r2dbc.setWorkspaceId(jpa.getWorkspaceId());
        r2dbc.setConversationId(jpa.getConversationId());
        r2dbc.setMemoryType(jpa.getMemoryType());
        r2dbc.setContent(jpa.getContent());
        r2dbc.setSummary(jpa.getSummary());
        r2dbc.setContext(jpa.getContext());
        r2dbc.setKeywords(jpa.getKeywords());
        r2dbc.setEmotion(jpa.getEmotion());
        r2dbc.setImportance(jpa.getImportance());
        r2dbc.setAccessCount(jpa.getAccessCount());
        r2dbc.setLastAccessedAt(jpa.getLastAccessedAt());
        r2dbc.setDecayFactor(jpa.getDecayFactor());
        r2dbc.setEmbedding(jpa.getEmbedding());
        r2dbc.setSource(jpa.getSource());
        r2dbc.setSourceId(jpa.getSourceId());
        r2dbc.setRelatedMemories(jpa.getRelatedMemories());
        r2dbc.setMetadata(jpa.getMetadata());
        r2dbc.setClassification(jpa.getClassification());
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
    public Memory toJpa() {
        Memory jpa = new Memory();
        jpa.setId(this.id);
        jpa.setAgentId(this.agentId);
        jpa.setWorkspaceId(this.workspaceId);
        jpa.setConversationId(this.conversationId);
        jpa.setMemoryType(this.memoryType);
        jpa.setContent(this.content);
        jpa.setSummary(this.summary);
        jpa.setContext(this.context);
        jpa.setKeywords(this.keywords);
        jpa.setEmotion(this.emotion);
        jpa.setImportance(this.importance);
        jpa.setAccessCount(this.accessCount);
        jpa.setLastAccessedAt(this.lastAccessedAt);
        jpa.setDecayFactor(this.decayFactor);
        jpa.setEmbedding(this.embedding);
        jpa.setSource(this.source);
        jpa.setSourceId(this.sourceId);
        jpa.setRelatedMemories(this.relatedMemories);
        jpa.setMetadata(this.metadata);
        jpa.setClassification(this.classification);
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

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getMemoryType() {
        return memoryType;
    }

    public void setMemoryType(String memoryType) {
        this.memoryType = memoryType;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getContext() {
        return context;
    }

    public void setContext(String context) {
        this.context = context;
    }

    public String getKeywords() {
        return keywords;
    }

    public void setKeywords(String keywords) {
        this.keywords = keywords;
    }

    public String getEmotion() {
        return emotion;
    }

    public void setEmotion(String emotion) {
        this.emotion = emotion;
    }

    public Integer getImportance() {
        return importance;
    }

    public void setImportance(Integer importance) {
        this.importance = importance;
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

    public Double getDecayFactor() {
        return decayFactor;
    }

    public void setDecayFactor(Double decayFactor) {
        this.decayFactor = decayFactor;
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

    public String getRelatedMemories() {
        return relatedMemories;
    }

    public void setRelatedMemories(String relatedMemories) {
        this.relatedMemories = relatedMemories;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    public String getClassification() {
        return classification;
    }

    public void setClassification(String classification) {
        this.classification = classification;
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