package com.weiransoft.woagent.business.swarm;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 智能体群组
 *
 * 此类采用"半不可变"设计模式：
 * - 核心标识字段（swarmId, name, description, createdAt）使用 final，确保群组身份不可改变
 * - 动态数据字段（agents, attributes, chatHistory）使用 ConcurrentHashMap，提供线程安全的并发修改
 *
 * 设计理由：
 * - 对于分布式多代理系统，群组身份（ID、名称）应该是不可变的，以确保一致性
 * - 群组内的代理成员、属性、聊天记录需要动态修改，使用 ConcurrentHashMap 保证线程安全
 * - lastModified 字段用于追踪群组最后修改时间
 *
 * 线程安全性：
 * - 所有 public 方法都是线程安全的
 * - 使用 ConcurrentHashMap 支持高并发读写操作
 * - chatHistory.getChatHistory() 返回副本，避免外部修改影响内部状态
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
public class Swarm {

    /**
     * MetaAgent属性键
     */
    public static final String ATTR_META_AGENT_ID = "metaAgentId";

    private final String swarmId;
    private final String name;
    private final String description;
    private final Map<String, String> agents;
    private final Map<String, Object> attributes;
    private final long createdAt;
    private long lastModified;

    /**
     * 群聊消息记录
     * key: message_id, value: ChatMessage
     */
    private final Map<String, ChatMessage> chatHistory;

    /**
     * 构造方法
     * @param swarmId 群组ID
     * @param name 群组名称
     * @param description 群组描述
     */
    public Swarm(String swarmId, String name, String description) {
        this.swarmId = swarmId;
        this.name = name;
        this.description = description;
        this.agents = new ConcurrentHashMap<>();
        this.attributes = new ConcurrentHashMap<>();
        this.chatHistory = new ConcurrentHashMap<>();
        this.createdAt = System.currentTimeMillis();
        this.lastModified = System.currentTimeMillis();
    }

    /**
     * 获取群组ID
     * @return 群组ID
     */
    public String getSwarmId() {
        return swarmId;
    }

    /**
     * 获取群组名称
     * @return 群组名称
     */
    public String getName() {
        return name;
    }

    /**
     * 获取群组描述
     * @return 群组描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public long getCreatedAt() {
        return createdAt;
    }

    /**
     * 获取最后修改时间
     * @return 最后修改时间
     */
    public long getLastModified() {
        return lastModified;
    }

    /**
     * 更新最后修改时间
     */
    public void updateLastModified() {
        this.lastModified = System.currentTimeMillis();
    }

    /**
     * 添加智能体
     * @param agentId 智能体ID
     * @param role 角色
     */
    public void addAgent(String agentId, String role) {
        updateLastModified();
        agents.put(agentId, role);
    }

    /**
     * 移除智能体
     * @param agentId 智能体ID
     */
    public void removeAgent(String agentId) {
        updateLastModified();
        agents.remove(agentId);
    }

    /**
     * 获取智能体角色
     * @param agentId 智能体ID
     * @return 角色
     */
    public String getAgentRole(String agentId) {
        return agents.get(agentId);
    }

    /**
     * 获取所有智能体
     * @return 智能体映射
     */
    public Map<String, String> getAgents() {
        return agents;
    }

    /**
     * 检查智能体是否存在
     * @param agentId 智能体ID
     * @return 是否存在
     */
    public boolean hasAgent(String agentId) {
        return agents.containsKey(agentId);
    }

    /**
     * 获取属性
     * @param name 属性名
     * @return 属性值
     */
    public Object getAttribute(String name) {
        return attributes.get(name);
    }

    /**
     * 设置属性
     * @param name 属性名
     * @param value 属性值
     */
    public void setAttribute(String name, Object value) {
        updateLastModified();
        attributes.put(name, value);
    }

    /**
     * 删除属性
     * @param name 属性名
     */
    public void removeAttribute(String name) {
        updateLastModified();
        attributes.remove(name);
    }

    /**
     * 获取所有属性
     * @return 属性映射
     */
    public Map<String, Object> getAttributes() {
        return attributes;
    }

    /**
     * 获取智能体数量
     * @return 智能体数量
     */
    public int getAgentCount() {
        return agents.size();
    }

    /**
     * 获取关联的MetaAgent ID
     *
     * @return MetaAgent ID，如果不存在返回null
     */
    public String getMetaAgentId() {
        return (String) attributes.get(ATTR_META_AGENT_ID);
    }

    /**
     * 设置MetaAgent ID
     *
     * 将此Swarm关联到指定的MetaAgent。
     *
     * @param metaAgentId MetaAgent ID
     */
    public void setMetaAgentId(String metaAgentId) {
        setAttribute(ATTR_META_AGENT_ID, metaAgentId);
    }

    /**
     * 检查是否存在MetaAgent
     *
     * @return 是否存在MetaAgent
     */
    public boolean hasMetaAgent() {
        return attributes.containsKey(ATTR_META_AGENT_ID) && attributes.get(ATTR_META_AGENT_ID) != null;
    }

    /**
     * 获取所有TaskAgent
     *
     * 返回除MetaAgent外的所有Agent ID列表。
     *
     * @return TaskAgent ID列表
     */
    public java.util.List<String> getTaskAgentIds() {
        return agents.keySet().stream()
                .filter(id -> !id.equals(getMetaAgentId()))
                .collect(java.util.stream.Collectors.toList());
    }

    /**
     * 获取所有TaskAgent及其角色
     *
     * @return TaskAgent ID到角色的映射
     */
    public java.util.Map<String, String> getTaskAgents() {
        String metaAgentId = getMetaAgentId();
        return agents.entrySet().stream()
                .filter(e -> !e.getKey().equals(metaAgentId))
                .collect(java.util.stream.Collectors.toMap(java.util.Map.Entry::getKey, java.util.Map.Entry::getValue));
    }

    /**
     * 发送群聊消息
     * @param senderId 发送者ID
     * @param senderName 发送者名称
     * @param content 消息内容
     * @param agentRole 发送者角色
     * @return 消息ID
     */
    public String sendMessage(String senderId, String senderName, String content, String agentRole) {
        updateLastModified();
        ChatMessage message = ChatMessage.create(senderId, senderName, content, agentRole);
        chatHistory.put(message.getMessageId(), message);
        return message.getMessageId();
    }

    /**
     * 获取所有聊天消息
     * @return 聊天消息列表
     */
    public java.util.List<ChatMessage> getChatHistory() {
        return new java.util.ArrayList<>(chatHistory.values());
    }

    /**
     * 获取聊天消息数量
     * @return 消息数量
     */
    public int getChatMessageCount() {
        return chatHistory.size();
    }

    /**
     * 清空聊天记录
     */
    public void clearChatHistory() {
        updateLastModified();
        chatHistory.clear();
    }

    /**
     * 恢复聊天历史消息
     * 用于从数据库加载历史消息
     * 
     * @param messageId 消息 ID
     * @param senderId 发送者 ID
     * @param senderName 发送者名称
     * @param content 消息内容
     * @param timestamp 时间戳
     * @param agentRole 发送者角色
     */
    public void restoreChatMessage(String messageId, String senderId, String senderName, 
                                   String content, long timestamp, String agentRole) {
        ChatMessage message = new ChatMessage(messageId, senderId, senderName, content, 
                                              java.time.Instant.ofEpochMilli(timestamp), agentRole);
        chatHistory.put(messageId, message);
    }
}
