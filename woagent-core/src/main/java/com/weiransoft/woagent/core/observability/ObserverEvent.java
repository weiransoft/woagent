package com.weiransoft.woagent.core.observability;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;

/**
 * 观察者事件
 * 表示系统运行中发生的各种事件
 *
 * 根据可观测性模块 PRD，支持的事件类型包括：
 * - 代理启动/停止事件
 * - LLM 请求/响应事件
 * - 工具调用事件
 * - 错误事件
 * - Swarm 操作事件
 * - 提供者回退事件
 * - 速率限制事件
 */
public class ObserverEvent implements Serializable {

    /**
     * 事件类型枚举
     */
    public enum EventType {
        // 代理相关
        AGENT_START("代理启动", "代理开始运行"),
        AGENT_STOP("代理停止", "代理停止运行"),
        AGENT_ERROR("代理错误", "代理运行出错"),

        // LLM 相关
        LLM_REQUEST("LLM请求", "向 LLM 发送请求"),
        LLM_RESPONSE("LLM响应", "收到 LLM 响应"),
        LLM_ERROR("LLM错误", "LLM 调用出错"),

        // 工具相关
        TOOL_CALL_START("工具调用开始", "开始调用工具"),
        TOOL_CALL_END("工具调用结束", "工具调用完成"),
        TOOL_ERROR("工具错误", "工具执行出错"),

        // 技能相关
        SKILL_INSTALL("技能安装", "安装新技能"),
        SKILL_UNINSTALL("技能卸载", "卸载技能"),
        SKILL_ENABLE("技能启用", "启用技能"),
        SKILL_DISABLE("技能禁用", "禁用技能"),
        SKILL_ERROR("技能错误", "技能执行出错"),

        // Swarm 相关
        SWARM_CREATE("Swarm创建", "创建智能体群组"),
        SWARM_TASK("Swarm任务", "执行群组任务"),
        SWARM_COMPLETE("Swarm完成", "群组任务完成"),
        SWARM_ERROR("Swarm错误", "群组执行出错"),

        // 系统相关
        SYSTEM_START("系统启动", "系统启动"),
        SYSTEM_STOP("系统停止", "系统停止"),
        CONFIG_CHANGE("配置变更", "系统配置变更"),

        // 提供者相关
        PROVIDER_FALLBACK("提供者回退", "切换到备用提供者"),
        RATE_LIMIT("速率限制", "触发速率限制"),
        TOKEN_USAGE("令牌使用", "令牌使用统计"),

        // 安全相关
        AUTH_SUCCESS("认证成功", "用户认证成功"),
        AUTH_FAILURE("认证失败", "用户认证失败"),
        PERMISSION_DENIED("权限拒绝", "权限检查拒绝"),

        // 任务相关
        TASK_CREATE("任务创建", "创建新任务"),
        TASK_UPDATE("任务更新", "更新任务"),
        TASK_DELETE("任务删除", "删除任务"),
        TASK_COMPLETE("任务完成", "任务执行完成"),
        TASK_ERROR("任务错误", "任务执行出错"),

        // 工作流相关
        WORKFLOW_START("工作流开始", "开始执行工作流"),
        WORKFLOW_PAUSE("工作流暂停", "暂停工作流"),
        WORKFLOW_RESUME("工作流恢复", "恢复工作流"),
        WORKFLOW_CANCEL("工作流取消", "取消工作流"),
        WORKFLOW_COMPLETE("工作流完成", "工作流执行完成"),
        WORKFLOW_ERROR("工作流错误", "工作流执行出错"),

        // 记忆相关
        MEMORY_ADD("记忆添加", "添加新记忆"),
        MEMORY_REMOVE("记忆移除", "移除记忆"),
        MEMORY_UPDATE("记忆更新", "更新记忆"),
        MEMORY_SEARCH("记忆搜索", "搜索记忆"),
        MEMORY_ERROR("记忆错误", "记忆操作出错"),

        // MCP 相关
        MCP_SERVER_REGISTER("MCP 服务器注册", "注册 MCP 服务器"),
        MCP_SERVER_UNREGISTER("MCP 服务器注销", "注销 MCP 服务器"),
        MCP_TOOL_DISCOVER("MCP 工具发现", "发现 MCP 工具"),
        MCP_ERROR("MCP 错误", "MCP 操作出错"),

        // 审批相关
        APPROVAL_REQUEST("审批请求", "创建审批请求"),
        APPROVAL_GRANT("审批批准", "审批被批准"),
        APPROVAL_REJECT("审批拒绝", "审批被拒绝"),
        APPROVAL_CANCEL("审批取消", "审批被取消"),
        APPROVAL_EXPIRE("审批过期", "审批请求过期"),

        // 共识相关
        CONSENSUS_CREATE("共识创建", "创建共识提案"),
        CONSENSUS_VOTE("共识投票", "参与共识投票"),
        CONSENSUS_COMPLETE("共识完成", "共识决策完成"),
        CONSENSUS_CANCEL("共识取消", "共识提案取消"),

        // 知识库相关
        KNOWLEDGE_SEARCH("知识搜索", "搜索知识库"),
        KNOWLEDGE_CREATE("知识创建", "创建知识条目"),
        KNOWLEDGE_UPDATE("知识更新", "更新知识条目"),
        KNOWLEDGE_DELETE("知识删除", "删除知识条目"),

        // 存储相关
        STORE_PUT("存储写入", "写入数据到存储"),
        STORE_GET("存储读取", "从存储读取数据"),
        STORE_DELETE("存储删除", "从存储删除数据"),

        // 上下文相关
        CONTEXT_ADD("上下文添加", "添加上下文消息"),
        CONTEXT_CLEAR("上下文清除", "清除上下文"),

        // 通用
        INFO("信息", "一般信息"),
        WARNING("警告", "警告信息"),
        ERROR("错误", "错误信息");

        private final String displayName;
        private final String description;

        EventType(String displayName, String description) {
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
     * 事件 ID
     */
    private final String eventId;

    /**
     * 事件类型
     */
    private final EventType eventType;

    /**
     * 事件消息
     */
    private final String message;

    /**
     * 事件时间戳
     */
    private final Instant timestamp;

    /**
     * 事件源
     */
    private final String source;

    /**
     * 关联的智能体 ID
     */
    private String agentId;

    /**
     * 关联的会话 ID
     */
    private String sessionId;

    /**
     * 关联的任务 ID
     */
    private String taskId;

    /**
     * 关联的 Trace ID
     */
    private String traceId;

    /**
     * 关联的 Span ID
     */
    private String spanId;

    /**
     * 提供者名称
     */
    private String provider;

    /**
     * 模型名称
     */
    private String model;

    /**
     * 持续时间（毫秒）
     */
    private Long durationMs;

    /**
     * 令牌使用量
     */
    private TokenUsage tokenUsage;

    /**
     * 错误信息
     */
    private String error;

    /**
     * 扩展属性
     */
    private Map<String, Object> metadata;

    /**
     * 构造方法
     *
     * @param eventType 事件类型
     * @param message 事件消息
     * @param source 事件源
     */
    public ObserverEvent(EventType eventType, String message, String source) {
        this.eventId = java.util.UUID.randomUUID().toString();
        this.eventType = eventType;
        this.message = message;
        this.source = source;
        this.timestamp = Instant.now();
    }

    /**
     * 创建代理启动事件
     *
     * @param agentId 代理 ID
     * @return 事件实例
     */
    public static ObserverEvent agentStart(String agentId) {
        return new ObserverEvent(EventType.AGENT_START, "代理启动: " + agentId, "swarm")
                .setAgentId(agentId);
    }

    /**
     * 创建代理停止事件
     *
     * @param agentId 代理 ID
     * @return 事件实例
     */
    public static ObserverEvent agentStop(String agentId) {
        return new ObserverEvent(EventType.AGENT_STOP, "代理停止: " + agentId, "swarm")
                .setAgentId(agentId);
    }

    /**
     * 创建 LLM 请求事件
     *
     * @param provider 提供者
     * @param model 模型
     * @param sessionId 会话 ID
     * @return 事件实例
     */
    public static ObserverEvent llmRequest(String provider, String model, String sessionId) {
        return new ObserverEvent(EventType.LLM_REQUEST,
                String.format("LLM请求: %s/%s", provider, model), "llm")
                .setProvider(provider)
                .setModel(model)
                .setSessionId(sessionId);
    }

    /**
     * 创建 LLM 响应事件
     *
     * @param provider 提供者
     * @param model 模型
     * @param sessionId 会话 ID
     * @param durationMs 持续时间
     * @param tokenUsage 令牌使用
     * @return 事件实例
     */
    public static ObserverEvent llmResponse(String provider, String model, String sessionId,
                                          long durationMs, TokenUsage tokenUsage) {
        return new ObserverEvent(EventType.LLM_RESPONSE,
                String.format("LLM响应: %s/%s", provider, model), "llm")
                .setProvider(provider)
                .setModel(model)
                .setSessionId(sessionId)
                .setDurationMs(durationMs)
                .setTokenUsage(tokenUsage);
    }

    /**
     * 创建工具调用事件
     *
     * @param toolName 工具名称
     * @param taskId 任务 ID
     * @return 事件实例
     */
    public static ObserverEvent toolCallStart(String toolName, String taskId) {
        return new ObserverEvent(EventType.TOOL_CALL_START,
                "工具调用: " + toolName, "tools")
                .setTaskId(taskId);
    }

    /**
     * 创建错误事件
     *
     * @param error 错误信息
     * @param source 来源
     * @return 事件实例
     */
    public static ObserverEvent error(String error, String source) {
        return new ObserverEvent(EventType.ERROR, error, source)
                .setError(error);
    }

    // Setters

    public ObserverEvent setAgentId(String agentId) {
        this.agentId = agentId;
        return this;
    }

    public ObserverEvent setSessionId(String sessionId) {
        this.sessionId = sessionId;
        return this;
    }

    public ObserverEvent setTaskId(String taskId) {
        this.taskId = taskId;
        return this;
    }

    public ObserverEvent setTraceId(String traceId) {
        this.traceId = traceId;
        return this;
    }

    public ObserverEvent setSpanId(String spanId) {
        this.spanId = spanId;
        return this;
    }

    public ObserverEvent setProvider(String provider) {
        this.provider = provider;
        return this;
    }

    public ObserverEvent setModel(String model) {
        this.model = model;
        return this;
    }

    public ObserverEvent setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
        return this;
    }

    public ObserverEvent setTokenUsage(TokenUsage tokenUsage) {
        this.tokenUsage = tokenUsage;
        return this;
    }

    public ObserverEvent setError(String error) {
        this.error = error;
        return this;
    }

    public ObserverEvent setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
        return this;
    }

    // Getters

    public String getEventId() {
        return eventId;
    }

    public EventType getEventType() {
        return eventType;
    }

    public String getMessage() {
        return message;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public String getSource() {
        return source;
    }

    public String getAgentId() {
        return agentId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getTraceId() {
        return traceId;
    }

    public String getSpanId() {
        return spanId;
    }

    public String getProvider() {
        return provider;
    }

    public String getModel() {
        return model;
    }

    public Long getDurationMs() {
        return durationMs;
    }

    public TokenUsage getTokenUsage() {
        return tokenUsage;
    }

    public String getError() {
        return error;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    @Override
    public String toString() {
        return String.format("ObserverEvent{id=%s, type=%s, message='%s', timestamp=%s}",
                eventId, eventType, message, timestamp);
    }

    /**
     * 令牌使用统计
     */
    public static class TokenUsage implements Serializable {
        private int promptTokens;
        private int completionTokens;
        private int totalTokens;
        private double cost;

        public TokenUsage() {
        }

        public TokenUsage(int promptTokens, int completionTokens, int totalTokens) {
            this.promptTokens = promptTokens;
            this.completionTokens = completionTokens;
            this.totalTokens = totalTokens;
        }

        public TokenUsage(int promptTokens, int completionTokens, int totalTokens, double cost) {
            this.promptTokens = promptTokens;
            this.completionTokens = completionTokens;
            this.totalTokens = totalTokens;
            this.cost = cost;
        }

        public int getPromptTokens() {
            return promptTokens;
        }

        public void setPromptTokens(int promptTokens) {
            this.promptTokens = promptTokens;
        }

        public int getCompletionTokens() {
            return completionTokens;
        }

        public void setCompletionTokens(int completionTokens) {
            this.completionTokens = completionTokens;
        }

        public int getTotalTokens() {
            return totalTokens;
        }

        public void setTotalTokens(int totalTokens) {
            this.totalTokens = totalTokens;
        }

        /**
         * 获取成本
         * @return 成本（元）
         */
        public double getCost() {
            return cost;
        }

        /**
         * 设置成本
         * @param cost 成本（元）
         */
        public void setCost(double cost) {
            this.cost = cost;
        }
    }
}
