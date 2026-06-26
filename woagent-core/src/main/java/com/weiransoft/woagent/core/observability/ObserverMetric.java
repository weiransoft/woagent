package com.weiransoft.woagent.core.observability;

import java.io.Serializable;
import java.time.Instant;
import java.util.Map;

/**
 * 观察者指标
 * 表示系统运行中的各种性能指标
 *
 * 根据可观测性模块 PRD，支持的指标类型包括：
 * - 请求延迟
 * - 令牌使用量
 * - 活跃会话数
 * - 队列深度
 * - 错误率
 * - 吞吐量
 */
public class ObserverMetric implements Serializable {

    /**
     * 指标类型枚举
     */
    public enum MetricType {
        // 性能指标
        LATENCY("延迟", "请求延迟（毫秒）"),
        RESPONSE_TIME("响应时间", "系统响应时间（毫秒）"),
        THROUGHPUT("吞吐量", "单位时间内的请求数"),
        QUEUE_DEPTH("队列深度", "等待处理的队列长度"),

        // 资源指标
        MEMORY_USAGE("内存使用", "内存使用量（字节）"),
        CPU_USAGE("CPU使用", "CPU使用率（百分比）"),
        DISK_USAGE("磁盘使用", "磁盘使用量（字节）"),
        NETWORK_USAGE("网络使用", "网络使用量（字节）"),

        // 令牌指标
        TOKEN_USAGE("令牌使用", "令牌使用量"),
        TOKEN_RATE("令牌速率", "单位时间令牌使用量"),
        COST("成本", "API 调用成本"),

        // 会话指标
        ACTIVE_SESSIONS("活跃会话", "当前活跃会话数"),
        TOTAL_SESSIONS("总会话", "历史总会话数"),
        SESSION_DURATION("会话时长", "会话持续时间（秒）"),

        // 错误指标
        ERROR_COUNT("错误数", "错误发生次数"),
        ERROR_RATE("错误率", "错误发生率"),
        FAILURE_COUNT("失败数", "失败发生次数"),

        // 代理指标
        ACTIVE_AGENTS("活跃代理", "当前活跃代理数"),
        AGENT_TASKS("代理任务", "代理任务数"),
        SWARM_SIZE("Swarm规模", "Swarm中的代理数量"),

        // 工具指标
        TOOL_CALLS("工具调用", "工具调用次数"),
        TOOL_DURATION("工具耗时", "工具执行时间（毫秒）"),

        // 自定义
        CUSTOM("自定义", "自定义指标");

        private final String displayName;
        private final String description;

        MetricType(String displayName, String description) {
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
     * 指标单位枚举
     */
    public enum MetricUnit {
        MILLISECONDS("ms", "毫秒"),
        SECONDS("s", "秒"),
        PERCENTAGE("%", "百分比"),
        COUNT("count", "次数"),
        BYTES("B", "字节"),
        KILOBYTES("KB", "千字节"),
        MEGABYTES("MB", "兆字节"),
        TOKENS("tokens", "令牌"),
        DOLLARS("$", "美元"),
        NONE("", "无单位");

        private final String symbol;
        private final String description;

        MetricUnit(String symbol, String description) {
            this.symbol = symbol;
            this.description = description;
        }

        public String getSymbol() {
            return symbol;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 指标 ID
     */
    private final String metricId;

    /**
     * 指标名称
     */
    private final String name;

    /**
     * 指标类型
     */
    private final MetricType metricType;

    /**
     * 指标值
     */
    private final double value;

    /**
     * 指标单位
     */
    private final MetricUnit unit;

    /**
     * 指标时间戳
     */
    private final Instant timestamp;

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
     * 提供者名称
     */
    private String provider;

    /**
     * 模型名称
     */
    private String model;

    /**
     * 最小值
     */
    private Double minValue;

    /**
     * 最大值
     */
    private Double maxValue;

    /**
     * 样本数
     */
    private int sampleCount;

    /**
     * 扩展属性
     */
    private Map<String, Object> metadata;

    /**
     * 构造方法
     *
     * @param name 指标名称
     * @param metricType 指标类型
     * @param value 指标值
     * @param unit 指标单位
     */
    public ObserverMetric(String name, MetricType metricType, double value, MetricUnit unit) {
        this.metricId = java.util.UUID.randomUUID().toString();
        this.name = name;
        this.metricType = metricType;
        this.value = value;
        this.unit = unit;
        this.timestamp = Instant.now();
        this.sampleCount = 1;
    }

    /**
     * 创建延迟指标
     *
     * @param name 指标名称
     * @param latencyMs 延迟（毫秒）
     * @return 指标实例
     */
    public static ObserverMetric latency(String name, double latencyMs) {
        return new ObserverMetric(name, MetricType.LATENCY, latencyMs, MetricUnit.MILLISECONDS);
    }

    /**
     * 创建令牌使用指标
     *
     * @param tokens 令牌数
     * @return 指标实例
     */
    public static ObserverMetric tokenUsage(int tokens) {
        return new ObserverMetric("token_usage", MetricType.TOKEN_USAGE, tokens, MetricUnit.TOKENS);
    }

    /**
     * 创建活跃会话指标
     *
     * @param count 活跃会话数
     * @return 指标实例
     */
    public static ObserverMetric activeSessions(int count) {
        return new ObserverMetric("active_sessions", MetricType.ACTIVE_SESSIONS, count, MetricUnit.COUNT);
    }

    /**
     * 创建队列深度指标
     *
     * @param depth 队列深度
     * @return 指标实例
     */
    public static ObserverMetric queueDepth(int depth) {
        return new ObserverMetric("queue_depth", MetricType.QUEUE_DEPTH, depth, MetricUnit.COUNT);
    }

    /**
     * 创建错误率指标
     *
     * @param rate 错误率
     * @return 指标实例
     */
    public static ObserverMetric errorRate(double rate) {
        return new ObserverMetric("error_rate", MetricType.ERROR_RATE, rate, MetricUnit.PERCENTAGE);
    }

    /**
     * 创建吞吐量指标
     *
     * @param throughput 吞吐量
     * @return 指标实例
     */
    public static ObserverMetric throughput(double throughput) {
        return new ObserverMetric("throughput", MetricType.THROUGHPUT, throughput, MetricUnit.COUNT);
    }

    // Setters

    public ObserverMetric setAgentId(String agentId) {
        this.agentId = agentId;
        return this;
    }

    public ObserverMetric setSessionId(String sessionId) {
        this.sessionId = sessionId;
        return this;
    }

    public ObserverMetric setTaskId(String taskId) {
        this.taskId = taskId;
        return this;
    }

    public ObserverMetric setProvider(String provider) {
        this.provider = provider;
        return this;
    }

    public ObserverMetric setModel(String model) {
        this.model = model;
        return this;
    }

    public ObserverMetric setMinValue(Double minValue) {
        this.minValue = minValue;
        return this;
    }

    public ObserverMetric setMaxValue(Double maxValue) {
        this.maxValue = maxValue;
        return this;
    }

    public ObserverMetric setSampleCount(int sampleCount) {
        this.sampleCount = sampleCount;
        return this;
    }

    public ObserverMetric setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
        return this;
    }

    // Getters

    public String getMetricId() {
        return metricId;
    }

    public String getName() {
        return name;
    }

    public MetricType getMetricType() {
        return metricType;
    }

    public double getValue() {
        return value;
    }

    public MetricUnit getUnit() {
        return unit;
    }

    public Instant getTimestamp() {
        return timestamp;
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

    public String getProvider() {
        return provider;
    }

    public String getModel() {
        return model;
    }

    public Double getMinValue() {
        return minValue;
    }

    public Double getMaxValue() {
        return maxValue;
    }

    public int getSampleCount() {
        return sampleCount;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    @Override
    public String toString() {
        return String.format("ObserverMetric{id=%s, name='%s', type=%s, value=%.2f %s, timestamp=%s}",
                metricId, name, metricType, value, unit.getSymbol(), timestamp);
    }
}
