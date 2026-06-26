package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 会话消息实体
 * 用于 ContextManager 的数据库持久化存储
 * 
 * 存储每个会话的消息历史，支持：
 * - 多会话隔离
 * - 消息类型区分（USER/ASSISTANT/SYSTEM）
 * - 消息时间排序
 * - 应用重启后恢复
 */
@Entity
@Table(name = "session_messages", indexes = {
    @Index(name = "idx_sm_session", columnList = "session_id"),
    @Index(name = "idx_sm_session_seq", columnList = "session_id,sequence"),
    @Index(name = "idx_sm_session_time", columnList = "session_id,created_at"),
    @Index(name = "idx_sm_created_at", columnList = "created_at")
})
public class SessionMessageEntity {

    /**
     * 消息ID（主键，自动生成UUID）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 会话ID
     */
    @Column(name = "session_id", length = 100, nullable = false)
    private String sessionId;

    /**
     * 消息序号（会话内自增，用于排序）
     */
    @Column(name = "sequence", nullable = false)
    private int sequence;

    /**
     * 消息角色类型
     * USER - 用户消息
     * ASSISTANT - 助手消息
     * SYSTEM - 系统消息
     */
    @Column(name = "role_type", length = 20, nullable = false)
    private String roleType;

    /**
     * 消息内容
     */
    @Column(name = "content", columnDefinition = "TEXT", nullable = false)
    private String content;

    /**
     * 消息元数据（JSON格式）
     * 存储额外信息如Token数、消息类型等
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * 工作空间ID（可选，用于多工作空间隔离）
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 默认构造方法
     */
    public SessionMessageEntity() {
        this.createdAt = Instant.now();
    }

    /**
     * 创建会话消息实体
     * 
     * @param sessionId 会话ID
     * @param sequence 消息序号
     * @param roleType 消息角色类型
     * @param content 消息内容
     * @return 会话消息实体
     */
    public static SessionMessageEntity create(String sessionId, int sequence, String roleType, String content) {
        SessionMessageEntity entity = new SessionMessageEntity();
        entity.setSessionId(sessionId);
        entity.setSequence(sequence);
        entity.setRoleType(roleType);
        entity.setContent(content);
        entity.setCreatedAt(Instant.now());
        return entity;
    }

    /**
     * JPA持久化前回调，确保创建时间存在
     */
    @PrePersist
    protected void onPersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    // ==================== Getters and Setters ====================

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public int getSequence() {
        return sequence;
    }

    public void setSequence(int sequence) {
        this.sequence = sequence;
    }

    public String getRoleType() {
        return roleType;
    }

    public void setRoleType(String roleType) {
        this.roleType = roleType;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }
}