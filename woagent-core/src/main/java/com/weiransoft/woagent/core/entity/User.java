package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 用户实体
 * 存储用户基本信息和偏好设置
 */
@Entity
@Table(name = "users")
public class User {

    /**
     * 用户ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 用户名（唯一）
     */
    @Column(name = "username", length = 100, unique = true, nullable = false)
    private String username;

    /**
     * 密码哈希
     */
    @Column(name = "password_hash", length = 256)
    private String passwordHash;

    /**
     * 显示名称
     */
    @Column(name = "display_name", length = 200)
    private String displayName;

    /**
     * 邮箱
     */
    @Column(name = "email", length = 256, unique = true)
    private String email;

    /**
     * 用户角色：BOSS, ADMIN, USER, AGENT
     */
    @Column(name = "role", length = 20, nullable = false)
    private String role = "USER";

    /**
     * 用户状态：ACTIVE, INACTIVE, SUSPENDED
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "ACTIVE";

    /**
     * 用户偏好设置（JSON格式）
     */
    @Column(name = "preferences", columnDefinition = "TEXT")
    private String preferences;

    /**
     * 头像URL
     */
    @Column(name = "avatar_url", length = 512)
    private String avatarUrl;

    /**
     * 最后登录时间
     */
    @Column(name = "last_login_at")
    private Instant lastLoginAt;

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
     * 创建用户
     */
    public static User create(String username, String role) {
        User user = new User();
        user.setUsername(username);
        user.setRole(role);
        user.setCreatedAt(Instant.now());
        user.setUpdatedAt(Instant.now());
        return user;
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

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getRole() {
        return role;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getPreferences() {
        return preferences;
    }

    public void setPreferences(String preferences) {
        this.preferences = preferences;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public Instant getLastLoginAt() {
        return lastLoginAt;
    }

    public void setLastLoginAt(Instant lastLoginAt) {
        this.lastLoginAt = lastLoginAt;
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
