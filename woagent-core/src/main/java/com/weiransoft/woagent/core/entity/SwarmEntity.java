package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 智能体群组实体
 * 存储智能体群组的配置和状态
 * 
 * 用于：
 * - 群组管理
 * - 代理协作
 * - 任务分配
 */
@Entity
@Table(name = "swarms", indexes = {
    @Index(name = "idx_swarms_name", columnList = "name"),
    @Index(name = "idx_swarms_workspace", columnList = "workspace_id"),
    @Index(name = "idx_swarms_created", columnList = "created_at")
})
public class SwarmEntity {

    /**
     * 群组 ID（主键）
     */
    @Id
    @Column(name = "swarm_id", length = 36)
    private String swarmId;

    /**
     * 群组名称
     */
    @Column(name = "name", length = 200, nullable = false)
    private String name;

    /**
     * 群组描述
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * 智能体映射（JSON 格式）
     * key: agentId, value: role
     */
    @Column(name = "agents", columnDefinition = "TEXT")
    private String agents;

    /**
     * 属性（JSON 格式）
     */
    @Column(name = "attributes", columnDefinition = "TEXT")
    private String attributes;

    /**
     * 工作空间 ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 创建者 ID
     */
    @Column(name = "created_by", length = 36)
    private String createdBy;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * 最后修改时间
     */
    @Column(name = "last_modified")
    private Instant lastModified;

    /**
     * 状态
     * ACTIVE, INACTIVE, ARCHIVED
     */
    @Column(name = "status", length = 20)
    private String status = "ACTIVE";

    /**
     * 标签（JSON 数组）
     */
    @Column(name = "tags", columnDefinition = "TEXT")
    private String tags;

    /**
     * 配置（JSON 格式）
     */
    @Column(name = "configuration", columnDefinition = "TEXT")
    private String configuration;

    /**
     * 团队提示词
     */
    @Column(name = "prompt", columnDefinition = "TEXT")
    private String prompt;

    /**
     * 群聊消息记录（JSON 格式）
     * 存储格式：[{messageId, senderId, senderName, content, timestamp, agentRole}, ...]
     */
    @Column(name = "chat_history", columnDefinition = "TEXT")
    private String chatHistory;

    /**
     * 默认构造方法
     */
    public SwarmEntity() {
        this.status = "ACTIVE";
    }

    /**
     * 创建群组实体
     * 
     * @param swarmId 群组 ID
     * @param name 名称
     * @param description 描述
     * @return 群组实体
     */
    public static SwarmEntity create(String swarmId, String name, String description) {
        SwarmEntity entity = new SwarmEntity();
        entity.setSwarmId(swarmId);
        entity.setName(name);
        entity.setDescription(description);
        entity.setCreatedAt(Instant.now());
        entity.setLastModified(Instant.now());
        return entity;
    }

    /**
     * 更新最后修改时间
     */
    public void touch() {
        this.lastModified = Instant.now();
    }

    /**
     * 激活群组
     */
    public void activate() {
        this.status = "ACTIVE";
        touch();
    }

    /**
     * 停用群组
     */
    public void deactivate() {
        this.status = "INACTIVE";
        touch();
    }

    /**
     * 归档群组
     */
    public void archive() {
        this.status = "ARCHIVED";
        touch();
    }

    @PrePersist
    protected void onPersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        lastModified = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        lastModified = Instant.now();
    }

    // Getters and Setters

    public String getSwarmId() {
        return swarmId;
    }

    public void setSwarmId(String swarmId) {
        this.swarmId = swarmId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getAgents() {
        return agents;
    }

    public void setAgents(String agents) {
        this.agents = agents;
    }

    public String getAttributes() {
        return attributes;
    }

    public void setAttributes(String attributes) {
        this.attributes = attributes;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getLastModified() {
        return lastModified;
    }

    public void setLastModified(Instant lastModified) {
        this.lastModified = lastModified;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public String getConfiguration() {
        return configuration;
    }

    public void setConfiguration(String configuration) {
        this.configuration = configuration;
    }

    public String getPrompt() {
        return prompt;
    }

    public void setPrompt(String prompt) {
        this.prompt = prompt;
    }

    public String getChatHistory() {
        return chatHistory;
    }

    public void setChatHistory(String chatHistory) {
        this.chatHistory = chatHistory;
    }
}
