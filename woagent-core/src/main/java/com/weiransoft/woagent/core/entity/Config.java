package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 配置实体
 * 存储应用层和用户层的配置项
 */
@Entity
@Table(name = "configs", indexes = {
    @Index(name = "idx_config_key", columnList = "config_key"),
    @Index(name = "idx_config_layer", columnList = "layer"),
    @Index(name = "idx_config_owner", columnList = "owner_id")
})
public class Config {

    /**
     * 配置ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 配置键
     */
    @Column(name = "config_key", length = 255, nullable = false)
    private String key;

    /**
     * 配置值
     */
    @Column(name = "config_value", columnDefinition = "TEXT")
    private String value;

    /**
     * 配置层级：SYSTEM, APPLICATION, USER, TASK
     */
    @Column(name = "layer", length = 20, nullable = false)
    private String layer;

    /**
     * 所有者ID（用户层为用户ID，任务层为任务ID）
     */
    @Column(name = "owner_id", length = 36)
    private String ownerId;

    /**
     * 数据类型：STRING, INTEGER, BOOLEAN, JSON
     */
    @Column(name = "data_type", length = 20)
    private String dataType = "STRING";

    /**
     * 安全级别：CRITICAL, HIGH, MEDIUM, LOW
     */
    @Column(name = "security_level", length = 20)
    private String securityLevel = "LOW";

    /**
     * 描述
     */
    @Column(name = "description", length = 500)
    private String description;

    /**
     * 是否加密存储
     */
    @Column(name = "encrypted", nullable = false)
    private boolean encrypted = false;

    /**
     * 版本号（用于乐观锁）
     */
    @Version
    @Column(name = "version")
    private Long version;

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
     * 创建应用配置
     */
    public static Config createApplicationConfig(String key, String value) {
        Config config = new Config();
        config.setKey(key);
        config.setValue(value);
        config.setLayer("APPLICATION");
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        return config;
    }

    /**
     * 创建用户配置
     */
    public static Config createUserConfig(String key, String value, String userId) {
        Config config = new Config();
        config.setKey(key);
        config.setValue(value);
        config.setLayer("USER");
        config.setOwnerId(userId);
        config.setCreatedAt(Instant.now());
        config.setUpdatedAt(Instant.now());
        return config;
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

    public String getKey() {
        return key;
    }

    public void setKey(String key) {
        this.key = key;
    }

    public String getValue() {
        return value;
    }

    public void setValue(String value) {
        this.value = value;
    }

    public String getLayer() {
        return layer;
    }

    public void setLayer(String layer) {
        this.layer = layer;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }

    public String getDataType() {
        return dataType;
    }

    public void setDataType(String dataType) {
        this.dataType = dataType;
    }

    public String getSecurityLevel() {
        return securityLevel;
    }

    public void setSecurityLevel(String securityLevel) {
        this.securityLevel = securityLevel;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public boolean isEncrypted() {
        return encrypted;
    }

    public void setEncrypted(boolean encrypted) {
        this.encrypted = encrypted;
    }

    public Long getVersion() {
        return version;
    }

    public void setVersion(Long version) {
        this.version = version;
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
