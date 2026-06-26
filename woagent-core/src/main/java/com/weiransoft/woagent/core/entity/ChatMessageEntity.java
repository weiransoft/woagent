package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 聊天消息实体
 * 存储 Swarm 模块的聊天消息记录
 * 
 * 用于：
 * - 消息追踪
 * - 对话历史
 * - Boss 交互
 */
@Entity
@Table(name = "chat_messages", indexes = {
    @Index(name = "idx_chat_run", columnList = "run_id"),
    @Index(name = "idx_chat_task", columnList = "task_id"),
    @Index(name = "idx_chat_type", columnList = "message_type"),
    @Index(name = "idx_chat_timestamp", columnList = "timestamp")
})
public class ChatMessageEntity {

    /**
     * 消息 ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "message_id", length = 36)
    private String messageId;

    /**
     * 运行 ID
     */
    @Column(name = "run_id", length = 36)
    private String runId;

    /**
     * 任务 ID
     */
    @Column(name = "task_id", length = 36)
    private String taskId;

    /**
     * 消息类型
     * AGENT_MESSAGE, BOSS_APPROVAL, CLARIFICATION, DISAGREEMENT, etc.
     */
    @Column(name = "message_type", length = 50, nullable = false)
    private String messageType;

    /**
     * 发送者 ID
     */
    @Column(name = "sender_id", length = 36)
    private String senderId;

    /**
     * 发送者名称
     */
    @Column(name = "sender_name", length = 200)
    private String senderName;

    /**
     * 接收者 ID
     */
    @Column(name = "recipient_id", length = 36)
    private String recipientId;

    /**
     * 消息内容
     */
    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    /**
     * 时间戳
     */
    @Column(name = "timestamp", nullable = false)
    private Instant timestamp;

    /**
     * 元数据（JSON 格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    /**
     * 工作空间 ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 会话 ID
     */
    @Column(name = "conversation_id", length = 36)
    private String conversationId;

    /**
     * 是否已读
     */
    @Column(name = "is_read")
    private boolean isRead = false;

    /**
     * 父消息 ID（用于回复）
     */
    @Column(name = "parent_message_id", length = 36)
    private String parentMessageId;

    /**
     * 默认构造方法
     */
    public ChatMessageEntity() {
        this.timestamp = Instant.now();
        this.isRead = false;
    }

    /**
     * 创建消息实体
     * 
     * @param messageType 消息类型
     * @param content 内容
     * @return 消息实体
     */
    public static ChatMessageEntity create(String messageType, String content) {
        ChatMessageEntity entity = new ChatMessageEntity();
        entity.setMessageType(messageType);
        entity.setContent(content);
        entity.setTimestamp(Instant.now());
        return entity;
    }

    /**
     * 标记为已读
     */
    public void markAsRead() {
        this.isRead = true;
    }

    @PrePersist
    protected void onPersist() {
        if (timestamp == null) {
            timestamp = Instant.now();
        }
    }

    // Getters and Setters

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public String getRunId() {
        return runId;
    }

    public void setRunId(String runId) {
        this.runId = runId;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getMessageType() {
        return messageType;
    }

    public void setMessageType(String messageType) {
        this.messageType = messageType;
    }

    public String getSenderId() {
        return senderId;
    }

    public void setSenderId(String senderId) {
        this.senderId = senderId;
    }

    public String getSenderName() {
        return senderName;
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getRecipientId() {
        return recipientId;
    }

    public void setRecipientId(String recipientId) {
        this.recipientId = recipientId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public boolean isRead() {
        return isRead;
    }

    public void setRead(boolean read) {
        isRead = read;
    }

    public String getParentMessageId() {
        return parentMessageId;
    }

    public void setParentMessageId(String parentMessageId) {
        this.parentMessageId = parentMessageId;
    }
}
