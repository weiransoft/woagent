package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 记忆标签关联实体
 * 用于多对多关联记忆和标签
 */
@Entity
@Table(name = "memory_tags", indexes = {
    @Index(name = "idx_memory_tag_memory", columnList = "memory_id"),
    @Index(name = "idx_memory_tag_tag", columnList = "tag_id")
})
public class MemoryTag {

    /**
     * 主键 ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 记忆 ID
     */
    @Column(name = "memory_id", length = 36, nullable = false)
    private String memoryId;

    /**
     * 标签 ID
     */
    @Column(name = "tag_id", length = 36, nullable = false)
    private String tagId;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * 创建者
     */
    @Column(name = "created_by", length = 50)
    private String createdBy;

    /**
     * 空构造器
     */
    public MemoryTag() {
    }

    /**
     * 构造器
     */
    public MemoryTag(String memoryId, String tagId) {
        this.memoryId = memoryId;
        this.tagId = tagId;
        this.createdAt = Instant.now();
    }

    /**
     * 构造器
     */
    public MemoryTag(String memoryId, String tagId, String createdBy) {
        this.memoryId = memoryId;
        this.tagId = tagId;
        this.createdBy = createdBy;
        this.createdAt = Instant.now();
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getMemoryId() {
        return memoryId;
    }

    public void setMemoryId(String memoryId) {
        this.memoryId = memoryId;
    }

    public String getTagId() {
        return tagId;
    }

    public void setTagId(String tagId) {
        this.tagId = tagId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    /**
     * 创建记忆标签关联
     */
    public static MemoryTag create(String memoryId, String tagId) {
        return new MemoryTag(memoryId, tagId);
    }

    /**
     * 创建记忆标签关联
     */
    public static MemoryTag create(String memoryId, String tagId, String createdBy) {
        return new MemoryTag(memoryId, tagId, createdBy);
    }

    @Override
    public String toString() {
        return "MemoryTag{" +
                "id='" + id + '\'' +
                ", memoryId='" + memoryId + '\'' +
                ", tagId='" + tagId + '\'' +
                ", createdAt=" + createdAt +
                '}';
    }
}
