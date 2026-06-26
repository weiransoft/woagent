package com.weiransoft.woagent.business.swarm.context;

import java.time.Instant;
import java.util.Map;

/**
 * 上下文消息
 * 存储在上下文中的消息
 */
public class ContextMessage {

    /**
     * 角色
     */
    private final String role;

    /**
     * 内容
     */
    private final String content;

    /**
     * 时间戳
     */
    private final Instant timestamp;

    /**
     * 名称（可选）
     */
    private String name;

    /**
     * 构造方法
     * 
     * @param role 角色
     * @param content 内容
     */
    public ContextMessage(String role, String content) {
        this.role = role;
        this.content = content;
        this.timestamp = Instant.now();
    }

    /**
     * 构造方法
     * 
     * @param role 角色
     * @param content 内容
     * @param name 名称
     */
    public ContextMessage(String role, String content, String name) {
        this(role, content);
        this.name = name;
    }

    // Getters

    public String getRole() {
        return role;
    }

    public String getContent() {
        return content;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    /**
     * 转换为 OpenAI 格式的消息
     * 
     * @return OpenAI 格式消息
     */
    public Map<String, String> toOpenAiFormat() {
        Map<String, String> message = new java.util.HashMap<>();
        message.put("role", role);
        message.put("content", content);
        if (name != null) {
            message.put("name", name);
        }
        return message;
    }

    @Override
    public String toString() {
        return String.format("[%s] %s", role, content);
    }
}
