package com.weiransoft.woagent.core.memory;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 记忆对象
 * 表示智能体的各种记忆类型
 */
public class Memory {

    /**
     * 记忆类型常量
     */
    public static final String TYPE_EPISODIC = "episodic"; // 情景记忆
    public static final String TYPE_SEMANTIC = "semantic"; // 语义记忆
    public static final String TYPE_PROCEDURAL = "procedural"; // 程序记忆

    /**
     * 记忆ID
     */
    private String id;

    /**
     * 记忆类型
     */
    private String type;

    /**
     * 记忆内容
     */
    private String content;

    /**
     * 记忆摘要
     */
    private String summary;

    /**
     * 智能体ID
     */
    private String agentId;

    /**
     * 记忆分类
     */
    private String classification;

    /**
     * 记忆标签
     */
    private List<String> tags;

    /**
     * 记忆来源
     */
    private String source;

    /**
     * 记忆可信度
     */
    private double confidence;

    /**
     * 记忆重要性
     */
    private double importance;

    /**
     * 记忆创建时间
     */
    private Instant createdAt;

    /**
     * 记忆更新时间
     */
    private Instant updatedAt;

    /**
     * 记忆过期时间
     */
    private Instant expiresAt;

    /**
     * 记忆元数据
     */
    private Map<String, Object> metadata;

    /**
     * 嵌入向量
     */
    private float[] embedding;

    /**
     * 访问次数
     */
    private int accessCount;

    /**
     * 最后访问时间
     */
    private Instant lastAccessedAt;

    /**
     * 空构造器
     */
    public Memory() {
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.accessCount = 0;
    }

    /**
     * 构造器
     */
    public Memory(String type, String content, String agentId) {
        this();
        this.type = type;
        this.content = content;
        this.agentId = agentId;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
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

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getClassification() {
        return classification;
    }

    public void setClassification(String classification) {
        this.classification = classification;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public double getConfidence() {
        return confidence;
    }

    public void setConfidence(double confidence) {
        this.confidence = confidence;
    }

    public double getImportance() {
        return importance;
    }

    public void setImportance(double importance) {
        this.importance = importance;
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

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Instant expiresAt) {
        this.expiresAt = expiresAt;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }

    public float[] getEmbedding() {
        return embedding;
    }

    public void setEmbedding(float[] embedding) {
        this.embedding = embedding;
    }

    public int getAccessCount() {
        return accessCount;
    }

    public void setAccessCount(int accessCount) {
        this.accessCount = accessCount;
    }

    public Instant getLastAccessedAt() {
        return lastAccessedAt;
    }

    public void setLastAccessedAt(Instant lastAccessedAt) {
        this.lastAccessedAt = lastAccessedAt;
    }

    /**
     * 增加访问次数
     */
    public void incrementAccessCount() {
        this.accessCount++;
        this.lastAccessedAt = Instant.now();
    }

    /**
     * 检查记忆是否过期
     */
    public boolean isExpired() {
        return expiresAt != null && Instant.now().isAfter(expiresAt);
    }

    /**
     * 检查记忆是否有效
     */
    public boolean isValid() {
        return !isExpired() && content != null && !content.isEmpty();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Memory memory = (Memory) o;
        return Objects.equals(id, memory.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return "Memory{" +
                "id='" + id + '\'' +
                ", type='" + type + '\'' +
                ", content='" + (content != null ? content.substring(0, Math.min(100, content.length())) + "..." : "") + '\'' +
                ", agentId='" + agentId + '\'' +
                ", classification='" + classification + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }

    /**
     * 记忆构建器
     */
    public static class Builder {
        private final Memory memory;

        public Builder() {
            this.memory = new Memory();
        }

        public Builder(String type, String content, String agentId) {
            this.memory = new Memory(type, content, agentId);
        }

        public Builder id(String id) {
            memory.setId(id);
            return this;
        }

        public Builder type(String type) {
            memory.setType(type);
            return this;
        }

        public Builder content(String content) {
            memory.setContent(content);
            return this;
        }

        public Builder summary(String summary) {
            memory.setSummary(summary);
            return this;
        }

        public Builder agentId(String agentId) {
            memory.setAgentId(agentId);
            return this;
        }

        public Builder classification(String classification) {
            memory.setClassification(classification);
            return this;
        }

        public Builder tags(List<String> tags) {
            memory.setTags(tags);
            return this;
        }

        public Builder source(String source) {
            memory.setSource(source);
            return this;
        }

        public Builder confidence(double confidence) {
            memory.setConfidence(confidence);
            return this;
        }

        public Builder importance(double importance) {
            memory.setImportance(importance);
            return this;
        }

        public Builder createdAt(Instant createdAt) {
            memory.setCreatedAt(createdAt);
            return this;
        }

        public Builder updatedAt(Instant updatedAt) {
            memory.setUpdatedAt(updatedAt);
            return this;
        }

        public Builder expiresAt(Instant expiresAt) {
            memory.setExpiresAt(expiresAt);
            return this;
        }

        public Builder metadata(Map<String, Object> metadata) {
            memory.setMetadata(metadata);
            return this;
        }

        public Builder embedding(float[] embedding) {
            memory.setEmbedding(embedding);
            return this;
        }

        public Builder accessCount(int accessCount) {
            memory.setAccessCount(accessCount);
            return this;
        }

        public Builder lastAccessedAt(Instant lastAccessedAt) {
            memory.setLastAccessedAt(lastAccessedAt);
            return this;
        }

        public Memory build() {
            return memory;
        }
    }
}
