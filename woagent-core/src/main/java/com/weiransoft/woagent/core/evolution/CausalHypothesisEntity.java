package com.weiransoft.woagent.core.evolution;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 因果假设实体
 *
 * 记录变异与性能提升之间的因果关系假设。
 * 支持追踪假设的提出、验证和结果。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Entity
@Table(name = "causal_hypothesis", indexes = {
    @Index(name = "idx_hypothesis_agent_id", columnList = "agent_id"),
    @Index(name = "idx_hypothesis_task_id", columnList = "task_id"),
    @Index(name = "idx_hypothesis_status", columnList = "status"),
    @Index(name = "idx_hypothesis_created_at", columnList = "created_at")
})
public class CausalHypothesisEntity {

    /**
     * 假设唯一标识符
     */
    @Id
    @Column(name = "hypothesis_id", length = 64)
    private String hypothesisId;

    /**
     * Agent ID
     */
    @Column(name = "agent_id", length = 64, nullable = false)
    private String agentId;

    /**
     * 任务ID
     */
    @Column(name = "task_id", length = 64)
    private String taskId;

    /**
     * 假设内容
     */
    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    /**
     * 假设类型
     */
    @Column(name = "hypothesis_type", length = 32)
    private String hypothesisType;

    /**
     * 相关组件ID（JSON数组）
     */
    @Column(name = "related_component_ids", columnDefinition = "TEXT")
    private String relatedComponentIds;

    /**
     * 相关变异ID
     */
    @Column(name = "mutation_id", length = 64)
    private String mutationId;

    /**
     * 预期结果
     */
    @Column(name = "expected_result", columnDefinition = "TEXT")
    private String expectedResult;

    /**
     * 实际结果
     */
    @Column(name = "actual_result", columnDefinition = "TEXT")
    private String actualResult;

    /**
     * 验证状态
     */
    @Column(name = "status", length = 32, nullable = false)
    private String status;

    /**
     * 置信度 (0.0-1.0)
     */
    @Column(name = "confidence")
    private Double confidence;

    /**
     * 验证时间
     */
    @Column(name = "validated_at")
    private Instant validatedAt;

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
     * 验证状态枚举
     */
    public enum HypothesisStatus {
        /**
         * 待验证
         */
        PENDING("待验证"),

        /**
         * 验证中
         */
        VALIDATING("验证中"),

        /**
         * 验证通过
         */
        CONFIRMED("验证通过"),

        /**
         * 验证失败
         */
        REJECTED("验证失败"),

        /**
         * 无法验证
         */
        UNVERIFIABLE("无法验证");

        private final String displayName;

        HypothesisStatus(String displayName) {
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
            status = HypothesisStatus.PENDING.name();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public String getHypothesisId() {
        return hypothesisId;
    }

    public void setHypothesisId(String hypothesisId) {
        this.hypothesisId = hypothesisId;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getHypothesisType() {
        return hypothesisType;
    }

    public void setHypothesisType(String hypothesisType) {
        this.hypothesisType = hypothesisType;
    }

    public String getRelatedComponentIds() {
        return relatedComponentIds;
    }

    public void setRelatedComponentIds(String relatedComponentIds) {
        this.relatedComponentIds = relatedComponentIds;
    }

    public String getMutationId() {
        return mutationId;
    }

    public void setMutationId(String mutationId) {
        this.mutationId = mutationId;
    }

    public String getExpectedResult() {
        return expectedResult;
    }

    public void setExpectedResult(String expectedResult) {
        this.expectedResult = expectedResult;
    }

    public String getActualResult() {
        return actualResult;
    }

    public void setActualResult(String actualResult) {
        this.actualResult = actualResult;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Double getConfidence() {
        return confidence;
    }

    public void setConfidence(Double confidence) {
        this.confidence = confidence;
    }

    public Instant getValidatedAt() {
        return validatedAt;
    }

    public void setValidatedAt(Instant validatedAt) {
        this.validatedAt = validatedAt;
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
