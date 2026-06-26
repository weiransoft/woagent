package com.weiransoft.woagent.core.entity.r2dbc;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * 聊天消息实体（R2DBC 响应式版本）
 * 
 * 用于响应式数据库访问，与 JPA 版本 ChatMessageEntity 共存
 * 
 * 迁移策略：
 * - 高频写入路径使用此响应式版本
 * - 保留 JPA 版本用于兼容性
 * 
 * @author WoAgent Team
 * @since 2026-06-13
 */
@Table("chat_messages")
public class ChatMessageEntityR2dbc {

    /**
     * 消息 ID（主键）
     */
    @Id
    @Column("message_id")
    private String messageId;

    /**
     * 运行 ID
     */
    @Column("run_id")
    private String runId;

    /**
     * 任务 ID
     */
    @Column("task_id")
    private String taskId;

    /**
     * 消息类型
     * AGENT_MESSAGE, BOSS_APPROVAL, CLARIFICATION, DISAGREEMENT, etc.
     */
    @Column("message_type")
    private String messageType;

    /**
     * 发送者 ID
     */
    @Column("sender_id")
    private String senderId;

    /**
     * 发送者名称
     */
    @Column("sender_name")
    private String senderName;

    /**
     * 接收者 ID
     */
    @Column("recipient_id")
    private String recipientId;

    /**
     * 消息内容
     */
    @Column("content")
    private String content;

    /**
     * 时间戳
     */
    @Column("timestamp")
    private Instant timestamp;

    /**
     * 元数据（JSON 格式）
     */
    @Column("metadata")
    private String metadata;

    /**
     * 工作空间 ID
     */
    @Column("workspace_id")
    private String workspaceId;

    /**
     * 会话 ID
     */
    @Column("conversation_id")
    private String conversationId;

    /**
     * 是否已读
     */
    @Column("is_read")
    private boolean isRead = false;

    /**
     * 父消息 ID（用于回复）
     */
    @Column("parent_message_id")
    private String parentMessageId;

    /**
     * 默认构造方法
     */
    public ChatMessageEntityR2dbc() {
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
    public static ChatMessageEntityR2dbc create(String messageType, String content) {
        ChatMessageEntityR2dbc entity = new ChatMessageEntityR2dbc();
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

    /**
     * 从 JPA 版本转换
     */
    public static ChatMessageEntityR2dbc fromJpa(com.weiransoft.woagent.core.entity.ChatMessageEntity jpa) {
        if (jpa == null) {
            return null;
        }
        ChatMessageEntityR2dbc r2dbc = new ChatMessageEntityR2dbc();
        r2dbc.setMessageId(jpa.getMessageId());
        r2dbc.setRunId(jpa.getRunId());
        r2dbc.setTaskId(jpa.getTaskId());
        r2dbc.setMessageType(jpa.getMessageType());
        r2dbc.setSenderId(jpa.getSenderId());
        r2dbc.setSenderName(jpa.getSenderName());
        r2dbc.setRecipientId(jpa.getRecipientId());
        r2dbc.setContent(jpa.getContent());
        r2dbc.setTimestamp(jpa.getTimestamp());
        r2dbc.setMetadata(jpa.getMetadata());
        r2dbc.setWorkspaceId(jpa.getWorkspaceId());
        r2dbc.setConversationId(jpa.getConversationId());
        r2dbc.setRead(jpa.isRead());
        r2dbc.setParentMessageId(jpa.getParentMessageId());
        return r2dbc;
    }

    /**
     * 转换为 JPA 版本
     */
    public com.weiransoft.woagent.core.entity.ChatMessageEntity toJpa() {
        com.weiransoft.woagent.core.entity.ChatMessageEntity jpa = 
            new com.weiransoft.woagent.core.entity.ChatMessageEntity();
        jpa.setMessageId(this.messageId);
        jpa.setRunId(this.runId);
        jpa.setTaskId(this.taskId);
        jpa.setMessageType(this.messageType);
        jpa.setSenderId(this.senderId);
        jpa.setSenderName(this.senderName);
        jpa.setRecipientId(this.recipientId);
        jpa.setContent(this.content);
        jpa.setTimestamp(this.timestamp);
        jpa.setMetadata(this.metadata);
        jpa.setWorkspaceId(this.workspaceId);
        jpa.setConversationId(this.conversationId);
        jpa.setRead(this.isRead);
        jpa.setParentMessageId(this.parentMessageId);
        return jpa;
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
