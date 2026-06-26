package com.weiransoft.woagent.business.toolmarket.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 工具评分实体类
 * 用于持久化工具的平均评分信息
 */
@Entity
@Table(name = "tool_rating")
public class ToolRatingEntity {

    /**
     * 主键ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 工具ID
     */
    @Column(name = "tool_id", nullable = false, unique = true)
    private String toolId;

    /**
     * 平均评分
     */
    @Column(name = "average_rating", nullable = false)
    private Double averageRating = 0.0;

    /**
     * 总评分数
     */
    @Column(name = "total_ratings", nullable = false)
    private Integer totalRatings = 0;

    /**
     * 评分分布（1-5星的数量）
     * 使用 JSON 格式存储：{"1": 10, "2": 20, "3": 30, "4": 25, "5": 15}
     */
    @Column(name = "rating_distribution", columnDefinition = "TEXT")
    private String ratingDistribution;

    /**
     * 最后更新时间
     */
    @Column(name = "last_updated", nullable = false)
    private Instant lastUpdated;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    // Getters and Setters
    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getToolId() {
        return toolId;
    }

    public void setToolId(String toolId) {
        this.toolId = toolId;
    }

    public Double getAverageRating() {
        return averageRating;
    }

    public void setAverageRating(Double averageRating) {
        this.averageRating = averageRating;
    }

    public Integer getTotalRatings() {
        return totalRatings;
    }

    public void setTotalRatings(Integer totalRatings) {
        this.totalRatings = totalRatings;
    }

    public String getRatingDistribution() {
        return ratingDistribution;
    }

    public void setRatingDistribution(String ratingDistribution) {
        this.ratingDistribution = ratingDistribution;
    }

    public Instant getLastUpdated() {
        return lastUpdated;
    }

    public void setLastUpdated(Instant lastUpdated) {
        this.lastUpdated = lastUpdated;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
