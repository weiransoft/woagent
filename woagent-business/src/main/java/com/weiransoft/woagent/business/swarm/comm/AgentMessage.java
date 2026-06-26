package com.weiransoft.woagent.business.swarm.comm;

/**
 * Inter-Agent 通信协议
 *
 * 核心功能：
 * 1. 定义标准化的 AgentMessage 消息格式
 * 2. 支持多种消息类型（REQUEST/RESPONSE/PROGRESS/STATUS/QUERY/NOTIFICATION/ESCALATION/COMPLETION）
 * 3. 支持消息优先级和过期机制
 * 4. 支持消息持久化和追踪
 *
 * 消息类型：
 * - REQUEST: 请求消息，需要接收方处理
 * - RESPONSE: 响应消息，回复请求
 * - PROGRESS: 进度消息，报告任务进度
 * - STATUS: 状态消息，报告 Agent 状态
 * - QUERY: 查询消息，询问信息
 * - NOTIFICATION: 通知消息，单向信息传递
 * - ESCALATION: 升级消息，请求上级介入
 * - COMPLETION: 完成消息，报告任务完成
 *
 * @author Architect
 * @since 2026-03-29
 */
public class AgentMessage {

    /**
     * 消息ID
     */
    private String messageId;

    /**
     * 源 Agent ID
     */
    private String sourceAgentId;

    /**
     * 目标 Agent ID（可选，null 表示广播）
     */
    private String targetAgentId;

    /**
     * Swarm ID
     */
    private String swarmId;

    /**
     * 消息类型
     */
    private MessageType messageType;

    /**
     * 消息内容
     */
    private Object content;

    /**
     * 关联的任务 ID
     */
    private String taskId;

    /**
     * 消息优先级
     */
    private MessagePriority priority;

    /**
     * 消息过期时间（可选）
     */
    private Long expiresAt;

    /**
     * 是否需要持久化
     */
    private boolean persistent;

    /**
     * 消息时间戳
     */
    private Long timestamp;

    /**
     * 父消息 ID（用于追踪消息链）
     */
    private String parentMessageId;

    /**
     * 消息元数据
     */
    private MessageMetadata metadata;

    /**
     * 消息类型枚举
     */
    public enum MessageType {
        REQUEST("请求消息，需要接收方处理"),
        RESPONSE("响应消息，回复请求"),
        PROGRESS("进度消息，报告任务进度"),
        STATUS("状态消息，报告Agent状态"),
        QUERY("查询消息，询问信息"),
        NOTIFICATION("通知消息，单向信息传递"),
        ESCALATION("升级消息，请求上级介入"),
        COMPLETION("完成消息，报告任务完成");

        private final String description;

        MessageType(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 消息优先级枚举
     */
    public enum MessagePriority {
        LOW(1, "低优先级"),
        NORMAL(2, "普通优先级"),
        HIGH(3, "高优先级"),
        URGENT(4, "紧急优先级"),
        CRITICAL(5, "关键优先级");

        private final int level;
        private final String description;

        MessagePriority(int level, String description) {
            this.level = level;
            this.description = description;
        }

        public int getLevel() {
            return level;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 消息元数据
     */
    public static class MessageMetadata {
        /**
         * 相关文件列表
         */
        private java.util.List<String> relatedFiles;

        /**
         * 相关工具列表
         */
        private java.util.List<String> relatedTools;

        /**
         * 执行耗时（毫秒）
         */
        private Long executionTimeMs;

        /**
         * 重试次数
         */
        private int retryCount;

        /**
         * 原始请求 ID
         */
        private String correlationId;

        /**
         * 标签
         */
        private java.util.Map<String, String> tags;

        public java.util.List<String> getRelatedFiles() {
            return relatedFiles;
        }

        public void setRelatedFiles(java.util.List<String> relatedFiles) {
            this.relatedFiles = relatedFiles;
        }

        public java.util.List<String> getRelatedTools() {
            return relatedTools;
        }

        public void setRelatedTools(java.util.List<String> relatedTools) {
            this.relatedTools = relatedTools;
        }

        public Long getExecutionTimeMs() {
            return executionTimeMs;
        }

        public void setExecutionTimeMs(Long executionTimeMs) {
            this.executionTimeMs = executionTimeMs;
        }

        public int getRetryCount() {
            return retryCount;
        }

        public void setRetryCount(int retryCount) {
            this.retryCount = retryCount;
        }

        public String getCorrelationId() {
            return correlationId;
        }

        public void setCorrelationId(String correlationId) {
            this.correlationId = correlationId;
        }

        public java.util.Map<String, String> getTags() {
            return tags;
        }

        public void setTags(java.util.Map<String, String> tags) {
            this.tags = tags;
        }
    }

    // ==================== 构造函数 ====================

    /**
     * 无参构造函数
     */
    public AgentMessage() {
        this.timestamp = System.currentTimeMillis();
        this.priority = MessagePriority.NORMAL;
        this.persistent = false;
        this.metadata = new MessageMetadata();
    }

    /**
     * 基础构造函数
     */
    public AgentMessage(String messageId, String sourceAgentId, String targetAgentId,
                       MessageType messageType, Object content) {
        this();
        this.messageId = messageId;
        this.sourceAgentId = sourceAgentId;
        this.targetAgentId = targetAgentId;
        this.messageType = messageType;
        this.content = content;
    }

    // ==================== Builder 模式 ====================

    /**
     * 创建 Builder
     */
    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private final AgentMessage message = new AgentMessage();

        public Builder messageId(String messageId) {
            message.messageId = messageId;
            return this;
        }

        public Builder sourceAgentId(String sourceAgentId) {
            message.sourceAgentId = sourceAgentId;
            return this;
        }

        public Builder targetAgentId(String targetAgentId) {
            message.targetAgentId = targetAgentId;
            return this;
        }

        public Builder swarmId(String swarmId) {
            message.swarmId = swarmId;
            return this;
        }

        public Builder messageType(MessageType messageType) {
            message.messageType = messageType;
            return this;
        }

        public Builder content(Object content) {
            message.content = content;
            return this;
        }

        public Builder taskId(String taskId) {
            message.taskId = taskId;
            return this;
        }

        public Builder priority(MessagePriority priority) {
            message.priority = priority;
            return this;
        }

        public Builder expiresAt(Long expiresAt) {
            message.expiresAt = expiresAt;
            return this;
        }

        public Builder persistent(boolean persistent) {
            message.persistent = persistent;
            return this;
        }

        public Builder parentMessageId(String parentMessageId) {
            message.parentMessageId = parentMessageId;
            return this;
        }

        public Builder metadata(MessageMetadata metadata) {
            message.metadata = metadata;
            return this;
        }

        public AgentMessage build() {
            return message;
        }
    }

    // ==================== 便捷工厂方法 ====================

    /**
     * 创建请求消息
     */
    public static AgentMessage createRequest(String sourceAgentId, String targetAgentId,
                                            String taskId, Object content) {
        return builder()
            .messageId(java.util.UUID.randomUUID().toString())
            .sourceAgentId(sourceAgentId)
            .targetAgentId(targetAgentId)
            .messageType(MessageType.REQUEST)
            .taskId(taskId)
            .content(content)
            .build();
    }

    /**
     * 创建响应消息
     */
    public static AgentMessage createResponse(String sourceAgentId, String targetAgentId,
                                             String parentMessageId, Object content) {
        return builder()
            .messageId(java.util.UUID.randomUUID().toString())
            .sourceAgentId(sourceAgentId)
            .targetAgentId(targetAgentId)
            .messageType(MessageType.RESPONSE)
            .parentMessageId(parentMessageId)
            .content(content)
            .build();
    }

    /**
     * 创建进度消息
     */
    public static AgentMessage createProgress(String sourceAgentId, String targetAgentId,
                                             String taskId, int progressPercent) {
        return builder()
            .messageId(java.util.UUID.randomUUID().toString())
            .sourceAgentId(sourceAgentId)
            .targetAgentId(targetAgentId)
            .messageType(MessageType.PROGRESS)
            .taskId(taskId)
            .content(progressPercent)
            .build();
    }

    /**
     * 创建状态消息
     */
    public static AgentMessage createStatus(String sourceAgentId, String swarmId,
                                           String status) {
        return builder()
            .messageId(java.util.UUID.randomUUID().toString())
            .sourceAgentId(sourceAgentId)
            .swarmId(swarmId)
            .messageType(MessageType.STATUS)
            .content(status)
            .build();
    }

    /**
     * 创建通知消息
     */
    public static AgentMessage createNotification(String sourceAgentId, String swarmId,
                                                 String notification) {
        return builder()
            .messageId(java.util.UUID.randomUUID().toString())
            .sourceAgentId(sourceAgentId)
            .swarmId(swarmId)
            .messageType(MessageType.NOTIFICATION)
            .content(notification)
            .build();
    }

    /**
     * 创建完成消息
     */
    public static AgentMessage createCompletion(String sourceAgentId, String targetAgentId,
                                               String taskId, Object result) {
        return builder()
            .messageId(java.util.UUID.randomUUID().toString())
            .sourceAgentId(sourceAgentId)
            .targetAgentId(targetAgentId)
            .messageType(MessageType.COMPLETION)
            .taskId(taskId)
            .content(result)
            .build();
    }

    // ==================== 实用方法 ====================

    /**
     * 检查消息是否已过期
     */
    public boolean isExpired() {
        if (expiresAt == null) {
            return false;
        }
        return System.currentTimeMillis() > expiresAt;
    }

    /**
     * 检查是否是广播消息
     */
    public boolean isBroadcast() {
        return targetAgentId == null || targetAgentId.isEmpty();
    }

    /**
     * 检查消息是否紧急
     */
    public boolean isUrgent() {
        return priority != null &&
               (priority == MessagePriority.URGENT || priority == MessagePriority.CRITICAL);
    }

    /**
     * 获取消息年龄（毫秒）
     */
    public long getAgeMs() {
        if (timestamp == null) {
            return 0;
        }
        return System.currentTimeMillis() - timestamp;
    }

    /**
     * 添加相关文件
     */
    public void addRelatedFile(String file) {
        if (metadata.getRelatedFiles() == null) {
            metadata.setRelatedFiles(new java.util.ArrayList<>());
        }
        metadata.getRelatedFiles().add(file);
    }

    /**
     * 添加相关工具
     */
    public void addRelatedTool(String tool) {
        if (metadata.getRelatedTools() == null) {
            metadata.setRelatedTools(new java.util.ArrayList<>());
        }
        metadata.getRelatedTools().add(tool);
    }

    // ==================== Getter/Setter ====================

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public String getSourceAgentId() {
        return sourceAgentId;
    }

    public void setSourceAgentId(String sourceAgentId) {
        this.sourceAgentId = sourceAgentId;
    }

    public String getTargetAgentId() {
        return targetAgentId;
    }

    public void setTargetAgentId(String targetAgentId) {
        this.targetAgentId = targetAgentId;
    }

    public String getSwarmId() {
        return swarmId;
    }

    public void setSwarmId(String swarmId) {
        this.swarmId = swarmId;
    }

    public MessageType getMessageType() {
        return messageType;
    }

    public void setMessageType(MessageType messageType) {
        this.messageType = messageType;
    }

    public Object getContent() {
        return content;
    }

    public void setContent(Object content) {
        this.content = content;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public MessagePriority getPriority() {
        return priority;
    }

    public void setPriority(MessagePriority priority) {
        this.priority = priority;
    }

    public Long getExpiresAt() {
        return expiresAt;
    }

    public void setExpiresAt(Long expiresAt) {
        this.expiresAt = expiresAt;
    }

    public boolean isPersistent() {
        return persistent;
    }

    public void setPersistent(boolean persistent) {
        this.persistent = persistent;
    }

    public Long getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Long timestamp) {
        this.timestamp = timestamp;
    }

    public String getParentMessageId() {
        return parentMessageId;
    }

    public void setParentMessageId(String parentMessageId) {
        this.parentMessageId = parentMessageId;
    }

    public MessageMetadata getMetadata() {
        return metadata;
    }

    public void setMetadata(MessageMetadata metadata) {
        this.metadata = metadata;
    }

    // ==================== toString ====================

    @Override
    public String toString() {
        return "AgentMessage{" +
                "messageId='" + messageId + '\'' +
                ", sourceAgentId='" + sourceAgentId + '\'' +
                ", targetAgentId='" + targetAgentId + '\'' +
                ", swarmId='" + swarmId + '\'' +
                ", messageType=" + messageType +
                ", taskId='" + taskId + '\'' +
                ", priority=" + priority +
                ", isExpired=" + isExpired() +
                ", ageMs=" + getAgeMs() +
                '}';
    }
}