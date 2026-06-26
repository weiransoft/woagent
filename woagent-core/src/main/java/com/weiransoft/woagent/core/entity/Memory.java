package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 记忆实体
 * 存储智能体的记忆信息
 */
@Entity
@Table(name = "memories", indexes = {
    @Index(name = "idx_memory_agent", columnList = "agent_id"),
    @Index(name = "idx_memory_type", columnList = "memory_type"),
    @Index(name = "idx_memory_importance", columnList = "importance"),
    @Index(name = "idx_memory_created", columnList = "created_at")
})
public class Memory {

    /**
     * 记忆ID（主键）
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
     * 会话ID
     */
    @Column(name = "conversation_id", length = 36)
    private String conversationId;

    /**
     * 记忆类型：EPISODIC, SEMANTIC, PROCEDURAL, WORKING
     */
    @Column(name = "memory_type", length = 20, nullable = false)
    private String memoryType = "EPISODIC";

    /**
     * 记忆内容
     */
    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    /**
     * 摘要
     */
    @Column(name = "summary", length = 1000)
    private String summary;

    /**
     * 上下文信息（JSON格式）
     */
    @Column(name = "context", columnDefinition = "TEXT")
    private String context;

    /**
     * 关键词（JSON数组）
     */
    @Column(name = "keywords", columnDefinition = "TEXT")
    private String keywords;

    /**
     * 情感标签
     */
    @Column(name = "emotion", length = 50)
    private String emotion;

    /**
     * 重要性评分（1-10）
     */
    @Column(name = "importance")
    private Integer importance = 5;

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
     * 衰减因子（用于记忆遗忘）
     */
    @Column(name = "decay_factor")
    private Double decayFactor = 1.0;

    /**
     * 向量嵌入
     */
    @Column(name = "embedding", columnDefinition = "BLOB")
    private byte[] embedding;

    /**
     * 来源：CONVERSATION, TASK, FEEDBACK, MANUAL
     */
    @Column(name = "source", length = 20)
    private String source;

    /**
     * 来源ID
     */
    @Column(name = "source_id", length = 36)
    private String sourceId;

    /**
     * 关联记忆ID列表（JSON数组）
     */
    @Column(name = "related_memories", columnDefinition = "TEXT")
    private String relatedMemories;

    /**
     * 元数据（JSON 格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    /**
     * 知识分类级别
     */
    @Column(name = "classification", length = 50)
    private String classification;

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
     * 创建情景记忆
     */
    public static Memory createEpisodic(String agentId, String content, String context) {
        Memory memory = new Memory();
        memory.setAgentId(agentId);
        memory.setMemoryType("EPISODIC");
        memory.setContent(content);
        memory.setContext(context);
        memory.setSource("CONVERSATION");
        memory.setCreatedAt(Instant.now());
        memory.setUpdatedAt(Instant.now());
        return memory;
    }

    /**
     * 创建语义记忆
     */
    public static Memory createSemantic(String agentId, String content, String keywords) {
        Memory memory = new Memory();
        memory.setAgentId(agentId);
        memory.setMemoryType("SEMANTIC");
        memory.setContent(content);
        memory.setKeywords(keywords);
        memory.setSource("MANUAL");
        memory.setImportance(7);
        memory.setCreatedAt(Instant.now());
        memory.setUpdatedAt(Instant.now());
        return memory;
    }

    /**
     * 创建程序记忆
     */
    public static Memory createProcedural(String agentId, String content, String summary) {
        Memory memory = new Memory();
        memory.setAgentId(agentId);
        memory.setMemoryType("PROCEDURAL");
        memory.setContent(content);
        memory.setSummary(summary);
        memory.setSource("TASK");
        memory.setImportance(8);
        memory.setCreatedAt(Instant.now());
        memory.setUpdatedAt(Instant.now());
        return memory;
    }

    /**
     * 增加访问次数
     */
    public void incrementAccess() {
        this.accessCount = (this.accessCount == null ? 0 : this.accessCount) + 1;
        this.lastAccessedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 应用衰减
     */
    public void applyDecay(double decayRate) {
        this.decayFactor = this.decayFactor * (1 - decayRate);
        this.updatedAt = Instant.now();
    }

    /**
     * 计算记忆强度
     */
    public double calculateStrength() {
        double baseStrength = importance != null ? importance / 10.0 : 0.5;
        double accessBonus = Math.min(0.3, (accessCount != null ? accessCount : 0) * 0.03);
        return Math.min(1.0, baseStrength + accessBonus) * (decayFactor != null ? decayFactor : 1.0);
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

    /**
     * 获取文本内容
     * @return 文本内容
     */
    public String getText() {
        return content;
    }
}
