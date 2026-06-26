package com.weiransoft.woagent.core.evolution;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 前瞻性计划实体
 *
 * 存储Agent在进化过程中生成的前瞻性计划。
 * 基于洞见和假设，制定未来的改进方向。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Entity
@Table(name = "forward_plan", indexes = {
    @Index(name = "idx_plan_agent_id", columnList = "agent_id"),
    @Index(name = "idx_plan_status", columnList = "status"),
    @Index(name = "idx_plan_priority", columnList = "priority"),
    @Index(name = "idx_plan_created_at", columnList = "created_at")
})
public class ForwardPlanEntity {

    /**
     * 计划唯一标识符
     */
    @Id
    @Column(name = "plan_id", length = 64)
    private String planId;

    /**
     * Agent ID
     */
    @Column(name = "agent_id", length = 64, nullable = false)
    private String agentId;

    /**
     * 计划标题
     */
    @Column(name = "title", length = 256, nullable = false)
    private String title;

    /**
     * 计划内容
     */
    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    /**
     * 计划类型
     */
    @Column(name = "plan_type", length = 32)
    private String planType;

    /**
     * 优先级
     */
    @Column(name = "priority", nullable = false)
    private Integer priority;

    /**
     * 目标代数
     */
    @Column(name = "target_generation")
    private Integer targetGeneration;

    /**
     * 关联的假设ID列表（JSON格式）
     */
    @Column(name = "related_hypothesis_ids", columnDefinition = "TEXT")
    private String relatedHypothesisIds;

    /**
     * 关联的洞见ID列表（JSON格式）
     */
    @Column(name = "related_insight_ids", columnDefinition = "TEXT")
    private String relatedInsightIds;

    /**
     * 预期效果
     */
    @Column(name = "expected_effect", columnDefinition = "TEXT")
    private String expectedEffect;

    /**
     * 实际效果
     */
    @Column(name = "actual_effect", columnDefinition = "TEXT")
    private String actualEffect;

    /**
     * 状态
     */
    @Column(name = "status", length = 32, nullable = false)
    private String status;

    /**
     * 执行时间线
     */
    @Column(name = "timeline", columnDefinition = "TEXT")
    private String timeline;

    /**
     * 检查点
     */
    @Column(name = "checkpoints", columnDefinition = "TEXT")
    private String checkpoints;

    /**
     * 执行开始时间
     */
    @Column(name = "started_at")
    private Instant startedAt;

    /**
     * 完成时间
     */
    @Column(name = "completed_at")
    private Instant completedAt;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * 元数据（JSON格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    /**
     * 计划状态枚举
     */
    public enum PlanStatus {
        /**
         * 待执行
         */
        PENDING("待执行"),

        /**
         * 执行中
         */
        IN_PROGRESS("执行中"),

        /**
         * 已完成
         */
        COMPLETED("已完成"),

        /**
         * 已取消
         */
        CANCELLED("已取消"),

        /**
         * 已失败
         */
        FAILED("已失败");

        private final String displayName;

        PlanStatus(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    /**
     * 计划类型枚举
     */
    public enum PlanType {
        /**
         * 变异策略改进
         */
        MUTATION_IMPROVEMENT("变异策略改进"),

        /**
         * 评估标准调整
         */
        EVALUATION_ADJUSTMENT("评估标准调整"),

        /**
         * 选择策略优化
         */
        SELECTION_OPTIMIZATION("选择策略优化"),

        /**
         * 跨领域迁移
         */
        CROSS_DOMAIN_TRANSFER("跨领域迁移"),

        /**
         * 工具创新
         */
        TOOL_INNOVATION("工具创新"),

        /**
         * 其他
         */
        OTHER("其他");

        private final String displayName;

        PlanType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (status == null) {
            status = PlanStatus.PENDING.name();
        }
        if (priority == null) {
            priority = 5;
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public String getPlanId() {
        return planId;
    }

    public void setPlanId(String planId) {
        this.planId = planId;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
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

    public String getPlanType() {
        return planType;
    }

    public void setPlanType(String planType) {
        this.planType = planType;
    }

    public Integer getPriority() {
        return priority;
    }

    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    public Integer getTargetGeneration() {
        return targetGeneration;
    }

    public void setTargetGeneration(Integer targetGeneration) {
        this.targetGeneration = targetGeneration;
    }

    public String getRelatedHypothesisIds() {
        return relatedHypothesisIds;
    }

    public void setRelatedHypothesisIds(String relatedHypothesisIds) {
        this.relatedHypothesisIds = relatedHypothesisIds;
    }

    public String getRelatedInsightIds() {
        return relatedInsightIds;
    }

    public void setRelatedInsightIds(String relatedInsightIds) {
        this.relatedInsightIds = relatedInsightIds;
    }

    public String getExpectedEffect() {
        return expectedEffect;
    }

    public void setExpectedEffect(String expectedEffect) {
        this.expectedEffect = expectedEffect;
    }

    public String getActualEffect() {
        return actualEffect;
    }

    public void setActualEffect(String actualEffect) {
        this.actualEffect = actualEffect;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTimeline() {
        return timeline;
    }

    public void setTimeline(String timeline) {
        this.timeline = timeline;
    }

    public String getCheckpoints() {
        return checkpoints;
    }

    public void setCheckpoints(String checkpoints) {
        this.checkpoints = checkpoints;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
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

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }
}
