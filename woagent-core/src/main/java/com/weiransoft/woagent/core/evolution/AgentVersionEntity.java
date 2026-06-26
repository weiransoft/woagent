package com.weiransoft.woagent.core.evolution;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Agent版本实体
 *
 * 存储Agent的版本历史，支持种群进化管理。
 * 每次变异产生新版本时创建一条记录。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Entity
@Table(name = "agent_version", indexes = {
    @Index(name = "idx_version_agent_id", columnList = "agent_id"),
    @Index(name = "idx_version_generation", columnList = "generation"),
    @Index(name = "idx_version_performance", columnList = "performance_score"),
    @Index(name = "idx_version_created_at", columnList = "created_at")
})
public class AgentVersionEntity {

    /**
     * 版本唯一标识符
     */
    @Id
    @Column(name = "version_id", length = 64)
    private String versionId;

    /**
     * 所属Agent ID
     */
    @Column(name = "agent_id", length = 64, nullable = false)
    private String agentId;

    /**
     * 所属种群ID
     */
    @Column(name = "population_id", length = 64)
    private String populationId;

    /**
     * 代数（第几代变异）
     */
    @Column(name = "generation", nullable = false)
    private Integer generation;

    /**
     * 父版本ID（用于追溯）
     */
    @Column(name = "parent_version_id", length = 64)
    private String parentVersionId;

    /**
     * 版本编号
     */
    @Column(name = "version_number", length = 32)
    private String versionNumber;

    /**
     * 组件类型
     */
    @Column(name = "component_type", length = 32)
    private String componentType;

    /**
     * 组件内容（JSON格式）
     */
    @Column(name = "component_content", columnDefinition = "LONGTEXT")
    private String componentContent;

    /**
     * 组件描述
     */
    @Column(name = "component_description", columnDefinition = "TEXT")
    private String componentDescription;

    /**
     * 性能评分 (0-100)
     */
    @Column(name = "performance_score")
    private Double performanceScore;

    /**
     * 是否活跃版本
     */
    @Column(name = "is_active")
    private Boolean isActive;

    /**
     * 是否进入种群存档
     */
    @Column(name = "is_archived")
    private Boolean isArchived;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /**
     * 创建原因
     */
    @Column(name = "creation_reason", length = 128)
    private String creationReason;

    /**
     * 变异详情（JSON格式）
     */
    @Column(name = "mutation_details", columnDefinition = "TEXT")
    private String mutationDetails;

    /**
     * 元数据（JSON格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (isActive == null) {
            isActive = false;
        }
        if (isArchived == null) {
            isArchived = false;
        }
    }

    public String getVersionId() {
        return versionId;
    }

    public void setVersionId(String versionId) {
        this.versionId = versionId;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getPopulationId() {
        return populationId;
    }

    public void setPopulationId(String populationId) {
        this.populationId = populationId;
    }

    public Integer getGeneration() {
        return generation;
    }

    public void setGeneration(Integer generation) {
        this.generation = generation;
    }

    public String getParentVersionId() {
        return parentVersionId;
    }

    public void setParentVersionId(String parentVersionId) {
        this.parentVersionId = parentVersionId;
    }

    public String getVersionNumber() {
        return versionNumber;
    }

    public void setVersionNumber(String versionNumber) {
        this.versionNumber = versionNumber;
    }

    public String getComponentType() {
        return componentType;
    }

    public void setComponentType(String componentType) {
        this.componentType = componentType;
    }

    public String getComponentContent() {
        return componentContent;
    }

    public void setComponentContent(String componentContent) {
        this.componentContent = componentContent;
    }

    public String getComponentDescription() {
        return componentDescription;
    }

    public void setComponentDescription(String componentDescription) {
        this.componentDescription = componentDescription;
    }

    public Double getPerformanceScore() {
        return performanceScore;
    }

    public void setPerformanceScore(Double performanceScore) {
        this.performanceScore = performanceScore;
    }

    public Boolean getIsActive() {
        return isActive;
    }

    public void setIsActive(Boolean isActive) {
        this.isActive = isActive;
    }

    public Boolean getIsArchived() {
        return isArchived;
    }

    public void setIsArchived(Boolean isArchived) {
        this.isArchived = isArchived;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getCreationReason() {
        return creationReason;
    }

    public void setCreationReason(String creationReason) {
        this.creationReason = creationReason;
    }

    public String getMutationDetails() {
        return mutationDetails;
    }

    public void setMutationDetails(String mutationDetails) {
        this.mutationDetails = mutationDetails;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }
}
