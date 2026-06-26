package com.weiransoft.woagent.business.mcp;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MCP 消息基类
 * 定义 MCP 协议消息的基本结构
 * 
 * 根据 MCP 模块 PRD，MCP 消息用于：
 * - 客户端与服务端通信
 * - 工具调用和结果返回
 * - 资源访问和通知
 */
public abstract class McpMessage {

    /**
     * 消息 ID
     */
    protected final String messageId;

    /**
     * 消息类型
     */
    protected final MessageType messageType;

    /**
     * 时间戳
     */
    protected final Instant timestamp;

    /**
     * 元数据
     */
    protected final Map<String, Object> metadata;

    /**
     * 消息类型枚举
     */
    public enum MessageType {
        REQUEST("请求", "客户端请求消息"),
        RESPONSE("响应", "服务端响应消息"),
        NOTIFICATION("通知", "单向通知消息"),
        ERROR("错误", "错误消息");

        private final String displayName;
        private final String description;

        MessageType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 构造方法
     * 
     * @param messageType 消息类型
     */
    protected McpMessage(MessageType messageType) {
        this.messageId = UUID.randomUUID().toString();
        this.messageType = messageType;
        this.timestamp = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
    }

    /**
     * 设置元数据
     * 
     * @param key 键
     * @param value 值
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
    }

    /**
     * 获取元数据
     * 
     * @param key 键
     * @return 值
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    // Getters

    public String getMessageId() {
        return messageId;
    }

    public MessageType getMessageType() {
        return messageType;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    /**
     * 转换为 JSON 字符串
     * 
     * @return JSON 字符串
     */
    public abstract String toJson();
}
