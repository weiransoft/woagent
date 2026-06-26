package com.weiransoft.woagent.core.channels;

import java.util.HashMap;
import java.util.Map;

/**
 * 通道消息
 */
public class ChannelMessage {

    private final String messageId;
    private final String channelId;
    private final String senderId;
    private final String messageType;
    private final Object payload;
    private final Map<String, Object> metadata;
    private final long timestamp;

    /**
     * 构造方法
     * @param messageId 消息ID
     * @param channelId 通道ID
     * @param senderId 发送者ID
     * @param messageType 消息类型
     * @param payload 消息体
     */
    public ChannelMessage(String messageId, String channelId, String senderId, String messageType, Object payload) {
        this.messageId = messageId;
        this.channelId = channelId;
        this.senderId = senderId;
        this.messageType = messageType;
        this.payload = payload;
        this.metadata = null;
        this.timestamp = System.currentTimeMillis();
    }

    /**
     * 构造方法
     * @param messageId 消息ID
     * @param channelId 通道ID
     * @param senderId 发送者ID
     * @param messageType 消息类型
     * @param payload 消息体
     * @param metadata 元数据（深拷贝以保证不可变性）
     */
    public ChannelMessage(String messageId, String channelId, String senderId, String messageType, Object payload, Map<String, Object> metadata) {
        this.messageId = messageId;
        this.channelId = channelId;
        this.senderId = senderId;
        this.messageType = messageType;
        this.payload = payload;
        // 深拷贝元数据以保证不可变性
        if (metadata != null) {
            this.metadata = new HashMap<>(metadata);
        } else {
            this.metadata = null;
        }
        this.timestamp = System.currentTimeMillis();
    }

    /**
     * 获取消息ID
     * @return 消息ID
     */
    public String getMessageId() {
        return messageId;
    }

    /**
     * 获取通道ID
     * @return 通道ID
     */
    public String getChannelId() {
        return channelId;
    }

    /**
     * 获取发送者ID
     * @return 发送者ID
     */
    public String getSenderId() {
        return senderId;
    }

    /**
     * 获取消息类型
     * @return 消息类型
     */
    public String getMessageType() {
        return messageType;
    }

    /**
     * 获取消息体
     * @return 消息体
     */
    public Object getPayload() {
        return payload;
    }

    /**
     * 获取元数据
     * @return 元数据
     */
    public Map<String, Object> getMetadata() {
        return metadata;
    }

    /**
     * 获取时间戳
     * @return 时间戳
     */
    public long getTimestamp() {
        return timestamp;
    }

    /**
     * 获取消息内容
     * @return 消息内容
     */
    public String getContent() {
        return payload != null ? payload.toString() : null;
    }

    /**
     * 获取文本内容
     * @return 文本内容
     */
    public String getText() {
        return getContent();
    }
}
