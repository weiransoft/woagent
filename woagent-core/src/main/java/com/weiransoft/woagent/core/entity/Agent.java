package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 智能体实体
 * 存储智能体的配置和状态信息
 */
@Entity
@Table(name = "agents", indexes = {
    @Index(name = "idx_agents_workspace", columnList = "workspace_id"),
    @Index(name = "idx_agents_type", columnList = "agent_type"),
    @Index(name = "idx_agents_status", columnList = "status")
})
public class Agent {

    /**
     * 智能体ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 工作空间ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 智能体名称
     */
    @Column(name = "name", length = 200, nullable = false)
    private String name;

    /**
     * 智能体类型
     */
    @Column(name = "agent_type", length = 50, nullable = false)
    private String agentType;

    /**
     * 描述
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * 状态：INITIALIZING, RUNNING, STOPPED, ERROR, PAUSED
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "INITIALIZING";

    /**
     * 能力列表（JSON数组）
     */
    @Column(name = "capabilities", columnDefinition = "TEXT")
    private String capabilities;

    /**
     * 配置（JSON格式）
     */
    @Column(name = "configuration", columnDefinition = "TEXT")
    private String configuration;

    /**
     * 灵魂ID
     */
    @Column(name = "soul_id", length = 36)
    private String soulId;

    /**
     * 模型提供商
     */
    @Column(name = "model_provider", length = 50)
    private String modelProvider;

    /**
     * 模型名称
     */
    @Column(name = "model_name", length = 100)
    private String modelName;

    /**
     * 系统提示词
     */
    @Column(name = "system_prompt", columnDefinition = "TEXT")
    private String systemPrompt;

    /**
     * 工具列表（JSON数组）
     */
    @Column(name = "tools", columnDefinition = "TEXT")
    private String tools;

    /**
     * 最大Token数
     */
    @Column(name = "max_tokens")
    private Integer maxTokens = 4096;

    /**
     * 温度参数
     */
    @Column(name = "temperature")
    private Double temperature = 0.7;

    /**
     * 创建者ID
     */
    @Column(name = "created_by", length = 36)
    private String createdBy;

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
     * 创建智能体
     */
    public static Agent create(String name, String type, String workspaceId) {
        Agent agent = new Agent();
        agent.setName(name);
        agent.setAgentType(type);
        agent.setWorkspaceId(workspaceId);
        agent.setCreatedAt(Instant.now());
        agent.setUpdatedAt(Instant.now());
        return agent;
    }

    /**
     * 启动智能体
     */
    public void start() {
        this.status = "RUNNING";
        this.updatedAt = Instant.now();
    }

    /**
     * 停止智能体
     */
    public void stop() {
        this.status = "STOPPED";
        this.updatedAt = Instant.now();
    }

    /**
     * 暂停智能体
     */
    public void pause() {
        this.status = "PAUSED";
        this.updatedAt = Instant.now();
    }

    /**
     * 设置错误状态
     */
    public void setError(String error) {
        this.status = "ERROR";
        this.updatedAt = Instant.now();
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

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getAgentType() {
        return agentType;
    }

    public void setAgentType(String agentType) {
        this.agentType = agentType;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getCapabilities() {
        return capabilities;
    }

    public void setCapabilities(String capabilities) {
        this.capabilities = capabilities;
    }

    public String getConfiguration() {
        return configuration;
    }

    public void setConfiguration(String configuration) {
        this.configuration = configuration;
    }

    public String getSoulId() {
        return soulId;
    }

    public void setSoulId(String soulId) {
        this.soulId = soulId;
    }

    public String getModelProvider() {
        return modelProvider;
    }

    public void setModelProvider(String modelProvider) {
        this.modelProvider = modelProvider;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public String getSystemPrompt() {
        return systemPrompt;
    }

    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
    }

    public String getTools() {
        return tools;
    }

    public void setTools(String tools) {
        this.tools = tools;
    }

    public Integer getMaxTokens() {
        return maxTokens;
    }

    public void setMaxTokens(Integer maxTokens) {
        this.maxTokens = maxTokens;
    }

    public Double getTemperature() {
        return temperature;
    }

    public void setTemperature(Double temperature) {
        this.temperature = temperature;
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

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
