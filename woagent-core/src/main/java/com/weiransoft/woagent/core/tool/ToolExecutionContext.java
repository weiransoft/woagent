package com.weiransoft.woagent.core.tool;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 工具执行上下文
 * 封装工具执行时的上下文信息，包括参数、元数据和执行环境
 */
public class ToolExecutionContext {

    /**
     * 执行 ID
     */
    private final String executionId;

    /**
     * 工具 ID
     */
    private final String toolId;

    /**
     * 执行参数
     */
    private final Map<String, Object> parameters;

    /**
     * 执行元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 执行环境信息
     */
    private final Map<String, Object> environment;

    /**
     * 调用者 ID
     */
    private String callerId;

    /**
     * 会话 ID
     */
    private String sessionId;

    /**
     * 请求超时时间（毫秒）
     */
    private long timeoutMs;

    /**
     * 构造方法
     * 
     * @param toolId 工具ID
     * @param parameters 执行参数
     */
    public ToolExecutionContext(String toolId, Map<String, Object> parameters) {
        this.executionId = java.util.UUID.randomUUID().toString();
        this.toolId = toolId;
        this.parameters = parameters != null ? new ConcurrentHashMap<>(parameters) : new ConcurrentHashMap<>();
        this.metadata = new ConcurrentHashMap<>();
        this.environment = new ConcurrentHashMap<>();
        this.timeoutMs = 30000;
    }

    /**
     * 创建构建器
     */
    public static Builder builder() {
        return new Builder();
    }

    /**
     * 获取参数
     */
    public Object getParameter(String key) {
        return parameters.get(key);
    }

    /**
     * 获取参数，带默认值
     */
    public Object getParameter(String key, Object defaultValue) {
        return parameters.getOrDefault(key, defaultValue);
    }

    /**
     * 获取字符串参数
     */
    public String getStringParameter(String key) {
        Object value = parameters.get(key);
        return value != null ? String.valueOf(value) : null;
    }

    /**
     * 获取字符串参数，带默认值
     */
    public String getStringParameter(String key, String defaultValue) {
        Object value = parameters.get(key);
        return value != null ? String.valueOf(value) : defaultValue;
    }

    /**
     * 获取整数参数
     */
    public Integer getIntegerParameter(String key) {
        Object value = parameters.get(key);
        if (value instanceof Integer) {
            return (Integer) value;
        } else if (value instanceof Number) {
            return ((Number) value).intValue();
        } else if (value instanceof String) {
            try {
                return Integer.parseInt((String) value);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }

    /**
     * 获取整数参数，带默认值
     */
    public int getIntegerParameter(String key, int defaultValue) {
        Integer value = getIntegerParameter(key);
        return value != null ? value : defaultValue;
    }

    /**
     * 获取布尔参数
     */
    public Boolean getBooleanParameter(String key) {
        Object value = parameters.get(key);
        if (value instanceof Boolean) {
            return (Boolean) value;
        } else if (value instanceof String) {
            return Boolean.parseBoolean((String) value);
        }
        return null;
    }

    /**
     * 获取布尔参数，带默认值
     */
    public boolean getBooleanParameter(String key, boolean defaultValue) {
        Boolean value = getBooleanParameter(key);
        return value != null ? value : defaultValue;
    }

    /**
     * 获取参数并转换为指定类型
     * 
     * @param key 参数名
     * @param type 目标类型
     * @return 转换后的参数值，如果不存在或转换失败则返回 null
     */
    @SuppressWarnings("unchecked")
    public <T> T getParameter(String key, Class<T> type) {
        Object value = parameters.get(key);
        if (value == null) {
            return null;
        }
        if (type.isInstance(value)) {
            return (T) value;
        }
        return null;
    }

    /**
     * 获取参数并转换为指定类型，带默认值
     * 
     * @param key 参数名
     * @param type 目标类型
     * @param defaultValue 默认值
     * @return 转换后的参数值，如果不存在或转换失败则返回默认值
     */
    @SuppressWarnings("unchecked")
    public <T> T getParameter(String key, Class<T> type, T defaultValue) {
        Object value = parameters.get(key);
        if (value == null) {
            return defaultValue;
        }
        if (type.isInstance(value)) {
            return (T) value;
        }
        return defaultValue;
    }

    /**
     * 设置元数据
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
    }

    /**
     * 获取元数据
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    /**
     * 设置环境变量
     */
    public void setEnvironment(String key, Object value) {
        environment.put(key, value);
    }

    /**
     * 获取环境变量
     */
    public Object getEnvironment(String key) {
        return environment.get(key);
    }

    // ========== Getters ==========

    public String getExecutionId() {
        return executionId;
    }

    public String getToolId() {
        return toolId;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public Map<String, Object> getEnvironment() {
        return environment;
    }

    public String getCallerId() {
        return callerId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public long getTimeoutMs() {
        return timeoutMs;
    }

    // ========== Builder ==========

    /**
     * 构建器类
     */
    public static class Builder {
        private String toolId;
        private Map<String, Object> parameters = new ConcurrentHashMap<>();
        private Map<String, Object> metadata = new ConcurrentHashMap<>();
        private Map<String, Object> environment = new ConcurrentHashMap<>();
        private String callerId;
        private String sessionId;
        private long timeoutMs = 30000;

        public Builder toolId(String toolId) {
            this.toolId = toolId;
            return this;
        }

        public Builder parameters(Map<String, Object> parameters) {
            this.parameters = new ConcurrentHashMap<>(parameters);
            return this;
        }

        public Builder parameter(String key, Object value) {
            this.parameters.put(key, value);
            return this;
        }

        public Builder metadata(String key, Object value) {
            this.metadata.put(key, value);
            return this;
        }

        public Builder environment(String key, Object value) {
            this.environment.put(key, value);
            return this;
        }

        public Builder callerId(String callerId) {
            this.callerId = callerId;
            return this;
        }

        public Builder sessionId(String sessionId) {
            this.sessionId = sessionId;
            return this;
        }

        public Builder timeoutMs(long timeoutMs) {
            this.timeoutMs = timeoutMs;
            return this;
        }

        public ToolExecutionContext build() {
            ToolExecutionContext context = new ToolExecutionContext(toolId, parameters);
            context.metadata.putAll(metadata);
            context.environment.putAll(environment);
            context.callerId = callerId;
            context.sessionId = sessionId;
            context.timeoutMs = timeoutMs;
            return context;
        }
    }
}
