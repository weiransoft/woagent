package com.weiransoft.woagent.business.boss.notification;

import com.weiransoft.woagent.business.swarm.comm.AgentMessage;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 通知消息模型
 * 统一的通知消息数据结构
 *
 * v3.0 改进：
 * - 增加 channelConfig 支持渠道特定配置
 * - 增加重试配置（maxRetries, retryInterval）
 *
 * @author Architect
 * @since 2026-04-03
 * @version 3.0
 */
public class NotificationMessage {

    /**
     * 消息唯一标识
     */
    private String messageId;

    /**
     * 通知标题
     */
    private String title;

    /**
     * 通知内容
     */
    private String content;

    /**
     * 消息优先级
     */
    private AgentMessage.MessagePriority priority;

    /**
     * 通知类型
     */
    private NotificationType type;

    /**
     * 扩展数据（用于模板渲染）
     */
    private Map<String, Object> data = new HashMap<>();

    /**
     * 消息时间戳
     */
    private Instant timestamp = Instant.now();

    /**
     * 渠道特定配置（v3.0 新增）
     * 例如：{"email": {"cc": ["admin@example.com"]}, "dingtalk": {"atMobiles": ["13800138000"]}}
     */
    private Map<String, Object> channelConfig = new HashMap<>();

    /**
     * 最大重试次数（v3.0 新增）
     */
    private int maxRetries = 3;

    /**
     * 重试间隔（v3.0 新增）
     */
    private Duration retryInterval = Duration.ofMinutes(1);

    /**
     * Agent ID（发送者）
     */
    private String agentId;

    /**
     * 任务 ID（关联任务）
     */
    private String taskId;

    public NotificationMessage() {
    }

    public NotificationMessage(String messageId, String title, String content,
                              AgentMessage.MessagePriority priority, NotificationType type,
                              Map<String, Object> data, Instant timestamp,
                              Map<String, Object> channelConfig, int maxRetries,
                              Duration retryInterval, String agentId, String taskId) {
        this.messageId = messageId;
        this.title = title;
        this.content = content;
        this.priority = priority;
        this.type = type;
        this.data = data != null ? data : new HashMap<>();
        this.timestamp = timestamp != null ? timestamp : Instant.now();
        this.channelConfig = channelConfig != null ? channelConfig : new HashMap<>();
        this.maxRetries = maxRetries;
        this.retryInterval = retryInterval != null ? retryInterval : Duration.ofMinutes(1);
        this.agentId = agentId;
        this.taskId = taskId;
    }

    public String getMessageId() {
        return messageId;
    }

    public void setMessageId(String messageId) {
        this.messageId = messageId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public AgentMessage.MessagePriority getPriority() {
        return priority;
    }

    public void setPriority(AgentMessage.MessagePriority priority) {
        this.priority = priority;
    }

    public NotificationType getType() {
        return type;
    }

    public void setType(NotificationType type) {
        this.type = type;
    }

    public Map<String, Object> getData() {
        return data;
    }

    public void setData(Map<String, Object> data) {
        this.data = data;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public Map<String, Object> getChannelConfig() {
        return channelConfig;
    }

    public void setChannelConfig(Map<String, Object> channelConfig) {
        this.channelConfig = channelConfig;
    }

    public int getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(int maxRetries) {
        this.maxRetries = maxRetries;
    }

    public Duration getRetryInterval() {
        return retryInterval;
    }

    public void setRetryInterval(Duration retryInterval) {
        this.retryInterval = retryInterval;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
 this.agentId = agentId;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String messageId;
        private String title;
        private String content;
        private AgentMessage.MessagePriority priority;
        private NotificationType type;
        private Map<String, Object> data = new HashMap<>();
        private Instant timestamp = Instant.now();
        private Map<String, Object> channelConfig = new HashMap<>();
        private int maxRetries = 3;
        private Duration retryInterval = Duration.ofMinutes(1);
        private String agentId;
        private String taskId;

        public Builder messageId(String messageId) {
            this.messageId = messageId;
            return this;
        }

        public Builder title(String title) {
            this.title = title;
            return this;
        }

        public Builder content(String content) {
            this.content = content;
            return this;
        }

        public Builder priority(AgentMessage.MessagePriority priority) {
            this.priority = priority;
            return this;
        }

        public Builder type(NotificationType type) {
            this.type = type;
            return this;
        }

        public Builder data(Map<String, Object> data) {
            this.data = data;
            return this;
        }

        public Builder timestamp(Instant timestamp) {
            this.timestamp = timestamp;
            return this;
        }

        public Builder channelConfig(Map<String, Object> channelConfig) {
            this.channelConfig = channelConfig;
            return this;
        }

        public Builder maxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
            return this;
        }

        public Builder retryInterval(Duration retryInterval) {
            this.retryInterval = retryInterval;
            return this;
        }

        public Builder agentId(String agentId) {
            this.agentId = agentId;
            return this;
        }

        public Builder taskId(String taskId) {
            this.taskId = taskId;
            return this;
        }

        public NotificationMessage build() {
            return new NotificationMessage(messageId, title, content, priority, type,
                    data, timestamp, channelConfig, maxRetries, retryInterval, agentId, taskId);
        }
    }

    /**
     * 获取渠道特定配置
     *
     * @param channelName 渠道名称
     * @return 渠道配置
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> getChannelConfig(String channelName) {
        Object config = channelConfig.get(channelName);
        if (config instanceof Map) {
            return (Map<String, Object>) config;
        }
        return new HashMap<>();
    }

    /**
     * 设置渠道特定配置
     *
     * @param channelName 渠道名称
     * @param config 配置内容
     */
    public void setChannelConfig(String channelName, Map<String, Object> config) {
        this.channelConfig.put(channelName, config);
    }

    /**
     * 添加扩展数据
     *
     * @param key 键
     * @param value 值
     */
    public void addData(String key, Object value) {
        this.data.put(key, value);
    }

    /**
     * 获取扩展数据
     *
     * @param key 键
     * @return 值
     */
    public Object getData(String key) {
        return this.data.get(key);
    }
}
