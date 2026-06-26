package com.weiransoft.woagent.business.toolmarket.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 用户评价实体类
 * 用于持久化用户对工具的具体评价内容
 */
@Entity
@Table(name = "tool_review")
public class ToolReviewEntity {

    /**
     * 主键ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * 评价ID（业务主键）
     */
    @Column(name = "review_id", nullable = false, unique = true)
    private String reviewId;

    /**
     * 工具ID
     */
    @Column(name = "tool_id", nullable = false, length = 255)
    private String toolId;

    /**
     * 用户ID
     */
    @Column(name = "user_id", nullable = false, length = 255)
    private String userId;

    /**
     * 评分（1-5）
     */
    @Column(name = "rating", nullable = false)
    private Integer rating;

    /**
     * 评价内容
     */
    @Column(name = "review", columnDefinition = "TEXT")
    private String review;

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

    public String getReviewId() {
        return reviewId;
    }

    public void setReviewId(String reviewId) {
        this.reviewId = reviewId;
    }

    public String getToolId() {
        return toolId;
    }

    public void setToolId(String toolId) {
        this.toolId = toolId;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public Integer getRating() {
        return rating;
    }

    public void setRating(Integer rating) {
        this.rating = rating;
    }

    public String getReview() {
        return review;
    }

    public void setReview(String review) {
        this.review = review;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
