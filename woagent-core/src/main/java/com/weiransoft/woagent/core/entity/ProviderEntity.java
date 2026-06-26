package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 供应商实体
 * 存储供应商的基本信息和配置
 * 
 * 用于：
 * - 供应商管理
 * - 模型同步
 * - 动态选择
 */
@Entity
@Table(name = "providers", indexes = {
    @Index(name = "idx_provider_name", columnList = "provider_name"),
    @Index(name = "idx_provider_type", columnList = "provider_type"),
    @Index(name = "idx_provider_enabled", columnList = "enabled"),
    @Index(name = "idx_provider_updated_at", columnList = "updated_at")
})
public class ProviderEntity {

    /**
     * 记录 ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    /**
     * 供应商名称
     */
    @Column(name = "provider_name", length = 50, nullable = false, unique = true)
    private String providerName;

    /**
     * 供应商类型（cloud, local）
     */
    @Column(name = "provider_type", length = 20, nullable = false)
    private String providerType;

    /**
     * API 基础 URL
     */
    @Column(name = "base_url", length = 500)
    private String baseUrl;

    /**
     * 默认对接方式
     */
    @Column(name = "default_connector", length = 50)
    private String defaultConnector;

    /**
     * 是否启用
     */
    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    /**
     * 优先级
     */
    @Column(name = "priority")
    private Integer priority = 0;

    /**
     * 健康状态
     */
    @Column(name = "healthy")
    private Boolean healthy = true;

    /**
     * 最后健康检查时间
     */
    @Column(name = "last_health_check")
    private LocalDateTime lastHealthCheck;

    /**
     * 模型数量
     */
    @Column(name = "model_count")
    private Integer modelCount = 0;

    /**
     * 供应商描述
     */
    @Column(name = "description", length = 500)
    private String description;

    /**
     * 供应商特定配置（JSON 格式）
     */
    @Column(name = "provider_config", columnDefinition = "TEXT")
    private String providerConfig;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * 最后同步时间
     */
    @Column(name = "last_sync_time")
    private LocalDateTime lastSyncTime;

    /**
     * 构造方法
     */
    public ProviderEntity() {
    }

    /**
     * 构造方法
     * @param providerName 供应商名称
     * @param providerType 供应商类型
     * @param baseUrl API 基础 URL
     */
    public ProviderEntity(String providerName, String providerType, String baseUrl) {
        this.providerName = providerName;
        this.providerType = providerType;
        this.baseUrl = baseUrl;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 更新时间
     */
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取记录 ID
     * @return 记录 ID
     */
    public String getId() {
        return id;
    }

    /**
     * 设置记录 ID
     * @param id 记录 ID
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * 获取供应商名称
     * @return 供应商名称
     */
    public String getProviderName() {
        return providerName;
    }

    /**
     * 设置供应商名称
     * @param providerName 供应商名称
     */
    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    /**
     * 获取供应商类型
     * @return 供应商类型
     */
    public String getProviderType() {
        return providerType;
    }

    /**
     * 设置供应商类型
     * @param providerType 供应商类型
     */
    public void setProviderType(String providerType) {
        this.providerType = providerType;
    }

    /**
     * 获取 API 基础 URL
     * @return API 基础 URL
     */
    public String getBaseUrl() {
        return baseUrl;
    }

    /**
     * 设置 API 基础 URL
     * @param baseUrl API 基础 URL
     */
    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /**
     * 获取默认对接方式
     * @return 默认对接方式
     */
    public String getDefaultConnector() {
        return defaultConnector;
    }

    /**
     * 设置默认对接方式
     * @param defaultConnector 默认对接方式
     */
    public void setDefaultConnector(String defaultConnector) {
        this.defaultConnector = defaultConnector;
    }

    /**
     * 获取是否启用
     * @return 是否启用
     */
    public Boolean getEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用
     * @param enabled 是否启用
     */
    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 获取优先级
     * @return 优先级
     */
    public Integer getPriority() {
        return priority;
    }

    /**
     * 设置优先级
     * @param priority 优先级
     */
    public void setPriority(Integer priority) {
        this.priority = priority;
    }

    /**
     * 获取健康状态
     * @return 健康状态
     */
    public Boolean getHealthy() {
        return healthy;
    }

    /**
     * 设置健康状态
     * @param healthy 健康状态
     */
    public void setHealthy(Boolean healthy) {
        this.healthy = healthy;
    }

    /**
     * 获取最后健康检查时间
     * @return 最后健康检查时间
     */
    public LocalDateTime getLastHealthCheck() {
        return lastHealthCheck;
    }

    /**
     * 设置最后健康检查时间
     * @param lastHealthCheck 最后健康检查时间
     */
    public void setLastHealthCheck(LocalDateTime lastHealthCheck) {
        this.lastHealthCheck = lastHealthCheck;
    }

    /**
     * 获取模型数量
     * @return 模型数量
     */
    public Integer getModelCount() {
        return modelCount;
    }

    /**
     * 设置模型数量
     * @param modelCount 模型数量
     */
    public void setModelCount(Integer modelCount) {
        this.modelCount = modelCount;
    }

    /**
     * 获取供应商描述
     * @return 供应商描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置供应商描述
     * @param description 供应商描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取供应商特定配置
     * @return 供应商特定配置
     */
    public String getProviderConfig() {
        return providerConfig;
    }

    /**
     * 设置供应商特定配置
     * @param providerConfig 供应商特定配置
     */
    public void setProviderConfig(String providerConfig) {
        this.providerConfig = providerConfig;
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间
     * @param createdAt 创建时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 获取更新时间
     * @return 更新时间
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置更新时间
     * @param updatedAt 更新时间
     */
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * 获取最后同步时间
     * @return 最后同步时间
     */
    public LocalDateTime getLastSyncTime() {
        return lastSyncTime;
    }

    /**
     * 设置最后同步时间
     * @param lastSyncTime 最后同步时间
     */
    public void setLastSyncTime(LocalDateTime lastSyncTime) {
        this.lastSyncTime = lastSyncTime;
    }
}
