package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 工作空间实体
 * 存储工作空间信息和配置
 */
@Entity
@Table(name = "workspaces", indexes = {
    @Index(name = "idx_ws_owner", columnList = "owner_id"),
    @Index(name = "idx_ws_status", columnList = "status")
})
public class Workspace {

    /**
     * 工作空间ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 工作空间名称
     */
    @Column(name = "name", length = 200, nullable = false)
    private String name;

    /**
     * 描述
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * 所有者ID
     */
    @Column(name = "owner_id", length = 36, nullable = false)
    private String ownerId;

    /**
     * 工作空间类型：PERSONAL, TEAM, PROJECT
     */
    @Column(name = "workspace_type", length = 20, nullable = false)
    private String workspaceType = "PERSONAL";

    /**
     * 状态：ACTIVE, ARCHIVED, DELETED
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "ACTIVE";

    /**
     * 成员列表（JSON格式）
     */
    @Column(name = "members", columnDefinition = "TEXT")
    private String members;

    /**
     * 配置（JSON格式）
     */
    @Column(name = "settings", columnDefinition = "TEXT")
    private String settings;

    /**
     * 存储路径
     */
    @Column(name = "storage_path", length = 512)
    private String storagePath;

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
     * 创建工作空间
     */
    public static Workspace create(String name, String ownerId, String type) {
        Workspace workspace = new Workspace();
        workspace.setName(name);
        workspace.setOwnerId(ownerId);
        workspace.setWorkspaceType(type);
        workspace.setCreatedAt(Instant.now());
        workspace.setUpdatedAt(Instant.now());
        return workspace;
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

    public String getOwnerId() {
        return ownerId;
    }

    public void setOwnerId(String ownerId) {
        this.ownerId = ownerId;
    }

    public String getWorkspaceType() {
        return workspaceType;
    }

    public void setWorkspaceType(String workspaceType) {
        this.workspaceType = workspaceType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getMembers() {
        return members;
    }

    public void setMembers(String members) {
        this.members = members;
    }

    public String getSettings() {
        return settings;
    }

    public void setSettings(String settings) {
        this.settings = settings;
    }

    public String getStoragePath() {
        return storagePath;
    }

    public void setStoragePath(String storagePath) {
        this.storagePath = storagePath;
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
