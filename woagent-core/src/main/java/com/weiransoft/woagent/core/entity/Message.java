package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 消息实体
 * 存储会话中的消息记录
 */
@Entity
@Table(name = "messages", indexes = {
    @Index(name = "idx_msg_conversation", columnList = "conversation_id"),
    @Index(name = "idx_msg_sender", columnList = "sender_id"),
    @Index(name = "idx_msg_created", columnList = "created_at")
})
public class Message {

    /**
     * 消息ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 会话ID
     */
    @Column(name = "conversation_id", length = 36, nullable = false)
    private String conversationId;

    /**
     * 发送者ID
     */
    @Column(name = "sender_id", length = 36)
    private String senderId;

    /**
     * 发送者类型：USER, AGENT, SYSTEM
     */
    @Column(name = "sender_type", length = 20, nullable = false)
    private String senderType = "USER";

    /**
     * 消息类型：TEXT, CODE, IMAGE, FILE, SYSTEM
     */
    @Column(name = "message_type", length = 20, nullable = false)
    private String messageType = "TEXT";

    /**
     * 消息内容
     */
    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    /**
     * Token 数量
     */
    @Column(name = "token_count")
    private Integer tokenCount;

    /**
     * 父消息ID（用于回复）
     */
    @Column(name = "parent_id", length = 36)
    private String parentId;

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
     * 创建消息
     */
    public static Message create(String conversationId, String senderId, String senderType, String content) {
        Message message = new Message();
        message.setConversationId(conversationId);
        message.setSenderId(senderId);
        message.setSenderType(senderType);
        message.setContent(content);
        message.setCreatedAt(Instant.now());
        return message;
    }

    @PrePersist
    protected void onPersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getSenderType() {
        return senderType;
    }

    public void setSenderType(String senderType) {
        this.senderType = senderType;
    }

    public String getMessageType() {
        return messageType;
    }

    public void setMessageType(String messageType) {
        this.messageType = messageType;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Integer getTokenCount() {
        return tokenCount;
    }

    public void setTokenCount(Integer tokenCount) {
        this.tokenCount = tokenCount;
    }

    public String getParentId() {
        return parentId;
    }

    public void setParentId(String parentId) {
        this.parentId = parentId;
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
}
