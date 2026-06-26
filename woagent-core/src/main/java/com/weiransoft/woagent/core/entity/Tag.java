package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 标签实体
 * 用于记忆的分类和管理
 */
@Entity
@Table(name = "tags", indexes = {
    @Index(name = "idx_tag_name", columnList = "name"),
    @Index(name = "idx_tag_dimension", columnList = "dimension"),
    @Index(name = "idx_tag_name_dimension", columnList = "name, dimension")
})
public class Tag {

    /**
     * 标签维度枚举
     */
    public enum TagDimension {
        /**
         * 领域
         */
        DOMAIN("领域", "知识所属领域"),

        /**
         * 类型
         */
        TYPE("类型", "知识内容类型"),

        /**
         * 时效
         */
        TIMELINESS("时效", "知识时效性"),

        /**
         * 重要性
         */
        IMPORTANCE("重要性", "知识重要程度"),

        /**
         * 适用范围
         */
        SCOPE("适用范围", "知识适用范围"),

        /**
         * 状态
         */
        STATUS("状态", "知识状态");

        private final String name;
        private final String description;

        TagDimension(String name, String description) {
            this.name = name;
            this.description = description;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        @Override
        public String toString() {
            return name;
        }
    }

    /**
     * 标签 ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 标签名称
     */
    @Column(name = "name", length = 100, nullable = false)
    private String name;

    /**
     * 标签维度
     */
    @Column(name = "dimension", length = 50, nullable = false)
    private String dimension;

    /**
     * 标签描述
     */
    @Column(name = "description", length = 500)
    private String description;

    /**
     * 使用次数
     */
    @Column(name = "usage_count")
    private Integer usageCount = 0;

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
     * 创建者
     */
    @Column(name = "created_by", length = 50)
    private String createdBy;

    /**
     * 空构造器
     */
    public Tag() {
    }

    /**
     * 构造器
     */
    public Tag(String name, TagDimension dimension, String description) {
        this.name = name;
        this.dimension = dimension.name();
        this.description = description;
        this.usageCount = 0;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 构造器
     */
    public Tag(String name, String dimension, String description) {
        this.name = name;
        this.dimension = dimension;
        this.description = description;
        this.usageCount = 0;
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
    }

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

    public String getDimension() {
        return dimension;
    }

    public void setDimension(String dimension) {
        this.dimension = dimension;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getUsageCount() {
        return usageCount;
    }

    public void setUsageCount(Integer usageCount) {
        this.usageCount = usageCount;
    }

    /**
     * 增加使用次数
     */
    public void incrementUsage() {
        this.usageCount = (this.usageCount == null ? 0 : this.usageCount) + 1;
        this.updatedAt = Instant.now();
    }

    /**
     * 减少使用次数
     */
    public void decrementUsage() {
        this.usageCount = (this.usageCount == null ? 0 : this.usageCount) - 1;
        if (this.usageCount < 0) {
            this.usageCount = 0;
        }
        this.updatedAt = Instant.now();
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

    /**
     * 创建标签
     */
    public static Tag create(String name, TagDimension dimension, String description) {
        return new Tag(name, dimension, description);
    }

    /**
     * 创建标签
     */
    public static Tag create(String name, String dimension, String description) {
        return new Tag(name, dimension, description);
    }

    /**
     * 获取维度枚举
     */
    public TagDimension getDimensionEnum() {
        try {
            return TagDimension.valueOf(this.dimension);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @Override
    public String toString() {
        return "Tag{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", dimension='" + dimension + '\'' +
                ", usageCount=" + usageCount +
                '}';
    }
}
