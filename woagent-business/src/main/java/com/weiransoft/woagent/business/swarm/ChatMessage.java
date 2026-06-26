package com.weiransoft.woagent.business.swarm;

import java.time.Instant;

/**
 * 聊天消息
 */
public class ChatMessage {

    private final String messageId;
    private final String senderId;
    private final String senderName;
    private final String content;
    private final Instant timestamp;
    private final String agentRole;

    /**
     * 构造方法
     * @param messageId 消息ID
     * @param senderId 发送者ID
     * @param senderName 发送者名称
     * @param content 消息内容
     * @param timestamp 时间戳
     * @param agentRole 发送者角色
     */
    public ChatMessage(String messageId, String senderId, String senderName, String content, Instant timestamp, String agentRole) {
        this.messageId = messageId;
        this.senderId = senderId;
        this.senderName = senderName;
        this.content = content;
        this.timestamp = timestamp;
        this.agentRole = agentRole;
    }

    /**
     * 创建聊天消息（静态工厂方法）
     * @param senderId 发送者ID
     * @param senderName 发送者名称
     * @param content 消息内容
     * @param agentRole 发送者角色
     * @return 聊天消息
     */
    public static ChatMessage create(String senderId, String senderName, String content, String agentRole) {
        return new ChatMessage(
            java.util.UUID.randomUUID().toString(),
            senderId,
            senderName,
            content,
            Instant.now(),
            agentRole
        );
    }

    /**
     * 获取消息ID
     * @return 消息ID
     */
    public String getMessageId() {
        return messageId;
    }

    /**
     * 获取发送者ID
     * @return 发送者ID
     */
    public String getSenderId() {
        return senderId;
    }

    /**
     * 获取发送者名称
     * @return 发送者名称
     */
    public String getSenderName() {
        return senderName;
    }

    /**
     * 获取消息内容
     * @return 消息内容
     */
    public String getContent() {
        return content;
    }

    /**
     * 获取时间戳
     * @return 时间戳
     */
    public Instant getTimestamp() {
        return timestamp;
    }

    /**
     * 获取发送者角色
     * @return 发送者角色
     */
    public String getAgentRole() {
        return agentRole;
    }

    @Override
    public String toString() {
        return String.format(
            "[%s] %s (%s): %s",
            timestamp,
            senderName,
            agentRole,
            content
        );
    }
}
