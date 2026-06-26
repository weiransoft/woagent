package com.weiransoft.woagent.business.swarm.context;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 智能体上下文
 * 存储智能体执行时的上下文信息
 * 
 * 根据智能代理集群模块 PRD，AgentContext 用于：
 * - 存储智能体变量
 * - 管理消息历史
 * - 追踪执行状态
 */
public class AgentContext {

    /**
     * 智能体 ID
     */
    private final String agentId;

    /**
     * 智能体类型
     */
    private final String agentType;

    /**
     * 上下文 ID
     */
    private final String contextId;

    /**
     * 父上下文 ID
     */
    private String parentId;

    /**
     * 运行 ID
     */
    private String runId;

    /**
     * 任务 ID
     */
    private String taskId;

    /**
     * 变量存储
     */
    private final Map<String, Object> variables;

    /**
     * 消息历史
     */
    private final List<ContextMessage> messages;

    /**
     * 执行状态
     */
    private ExecutionState state;

    /**
     * 创建时间
     */
    private Instant createdAt;

    /**
     * 更新时间
     */
    private Instant updatedAt;

    /**
     * 元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 执行状态枚举
     */
    public enum ExecutionState {
        INITIALIZED("已初始化", "上下文已创建"),
        RUNNING("运行中", "智能体正在执行"),
        WAITING("等待中", "等待输入或资源"),
        COMPLETED("已完成", "执行已完成"),
        FAILED("失败", "执行失败");

        private final String displayName;
        private final String description;

        ExecutionState(String displayName, String description) {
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
     * @param agentId 智能体 ID
     * @param agentType 智能体类型
     */
    public AgentContext(String agentId, String agentType) {
        this.agentId = agentId;
        this.agentType = agentType;
        this.contextId = UUID.randomUUID().toString();
        this.variables = new ConcurrentHashMap<>();
        this.messages = new ArrayList<>();
        this.state = ExecutionState.INITIALIZED;
        this.metadata = new ConcurrentHashMap<>();
    }

    /**
     * 设置变量
     * 
     * @param key 变量键
     * @param value 变量值
     */
    public void setVariable(String key, Object value) {
        variables.put(key, value);
    }

    /**
     * 获取变量
     * 
     * @param key 变量键
     * @return 变量值
     */
    public Object getVariable(String key) {
        return variables.get(key);
    }

    /**
     * 获取变量（带默认值）
     * 
     * @param key 变量键
     * @param defaultValue 默认值
     * @return 变量值
     */
    @SuppressWarnings("unchecked")
    public <T> T getVariable(String key, T defaultValue) {
        Object value = variables.get(key);
        if (value == null) {
            return defaultValue;
        }
        return (T) value;
    }

    /**
     * 获取字符串变量
     * 
     * @param key 变量键
     * @return 字符串值
     */
    public String getStringVariable(String key) {
        Object value = variables.get(key);
        return value != null ? value.toString() : null;
    }

    /**
     * 检查变量是否存在
     * 
     * @param key 变量键
     * @return 是否存在
     */
    public boolean hasVariable(String key) {
        return variables.containsKey(key);
    }

    /**
     * 移除变量
     * 
     * @param key 变量键
     */
    public void removeVariable(String key) {
        variables.remove(key);
    }

    /**
     * 添加消息
     * 
     * @param message 消息
     */
    public void addMessage(ContextMessage message) {
        messages.add(message);
    }

    /**
     * 添加用户消息
     * 
     * @param content 内容
     */
    public void addUserMessage(String content) {
        messages.add(new ContextMessage("user", content));
    }

    /**
     * 添加助手消息
     * 
     * @param content 内容
     */
    public void addAssistantMessage(String content) {
        messages.add(new ContextMessage("assistant", content));
    }

    /**
     * 添加系统消息
     * 
     * @param content 内容
     */
    public void addSystemMessage(String content) {
        messages.add(new ContextMessage("system", content));
    }

    /**
     * 获取最后一条消息
     * 
     * @return 最后一条消息
     */
    public ContextMessage getLastMessage() {
        if (messages.isEmpty()) {
            return null;
        }
        return messages.get(messages.size() - 1);
    }

    /**
     * 设置执行状态
     * 
     * @param state 执行状态
     */
    public void setState(ExecutionState state) {
        this.state = state;
        this.updatedAt = Instant.now();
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

    /**
     * 创建快照
     * 
     * @return 上下文快照
     */
    public ContextSnapshot createSnapshot() {
        return new ContextSnapshot(this);
    }

    // Getters and Setters

    public String getAgentId() {
        return agentId;
    }

    public String getAgentType() {
        return agentType;
    }

    public String getContextId() {
        return contextId;
    }

    public String getParentId() {
        return parentId;
    }

    public void setParentId(String parentId) {
        this.parentId = parentId;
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

    public Map<String, Object> getVariables() {
        return variables;
    }

    public List<ContextMessage> getMessages() {
        return messages;
    }

    public ExecutionState getState() {
        return state;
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

    public Map<String, Object> getMetadata() {
        return metadata;
    }
}
