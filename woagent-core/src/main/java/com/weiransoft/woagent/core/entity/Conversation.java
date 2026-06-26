package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 会话实体
 * 存储群聊对话和会话信息
 */
@Entity
@Table(name = "conversations", indexes = {
    @Index(name = "idx_conv_workspace", columnList = "workspace_id"),
    @Index(name = "idx_conv_user", columnList = "user_id"),
    @Index(name = "idx_conv_status", columnList = "status")
})
public class Conversation {

    /**
     * 会话ID（主键）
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
     * 用户ID
     */
    @Column(name = "user_id", length = 36)
    private String userId;

    /**
     * 会话标题
     */
    @Column(name = "title", length = 500)
    private String title;

    /**
     * 会话类型：CHAT, GROUP, TASK, WORKFLOW
     */
    @Column(name = "conversation_type", length = 20, nullable = false)
    private String conversationType = "CHAT";

    /**
     * 会话状态：ACTIVE, ARCHIVED, DELETED
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "ACTIVE";

    /**
     * 参与者列表（JSON格式）
     */
    @Column(name = "participants", columnDefinition = "TEXT")
    private String participants;

    /**
     * 消息数量
     */
    @Column(name = "message_count")
    private Integer messageCount = 0;

    /**
     * 最后一条消息摘要
     */
    @Column(name = "last_message", length = 500)
    private String lastMessage;

    /**
     * 最后活动时间
     */
    @Column(name = "last_activity_at")
    private Instant lastActivityAt;

    /**
     * 元数据（JSON格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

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
     * 创建新会话
     */
    public static Conversation create(String workspaceId, String userId, String type) {
        Conversation conversation = new Conversation();
        conversation.setWorkspaceId(workspaceId);
        conversation.setUserId(userId);
        conversation.setConversationType(type);
        conversation.setCreatedAt(Instant.now());
        conversation.setUpdatedAt(Instant.now());
        conversation.setLastActivityAt(Instant.now());
        return conversation;
    }

    /**
     * 增加消息计数
     */
    public void incrementMessageCount() {
        this.messageCount = (this.messageCount == null ? 0 : this.messageCount) + 1;
        this.lastActivityAt = Instant.now();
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

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getConversationType() {
        return conversationType;
    }

    public void setConversationType(String conversationType) {
        this.conversationType = conversationType;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getParticipants() {
        return participants;
    }

    public void setParticipants(String participants) {
        this.participants = participants;
    }

    public Integer getMessageCount() {
        return messageCount;
    }

    public void setMessageCount(Integer messageCount) {
        this.messageCount = messageCount;
    }

    public String getLastMessage() {
        return lastMessage;
    }

    public void setLastMessage(String lastMessage) {
        this.lastMessage = lastMessage;
    }

    public Instant getLastActivityAt() {
        return lastActivityAt;
    }

    public void setLastActivityAt(Instant lastActivityAt) {
        this.lastActivityAt = lastActivityAt;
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

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
