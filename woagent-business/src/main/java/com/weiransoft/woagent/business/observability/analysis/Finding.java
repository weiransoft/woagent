package com.weiransoft.woagent.business.observability.analysis;

import java.time.Instant;

/**
 * 分析发现
 * 表示分析过程中发现的具体问题或现象
 */
public class Finding {

    /**
     * 发现 ID
     */
    private String findingId;

    /**
     * 发现标题
     */
    private String title;

    /**
     * 发现描述
     */
    private String description;

    /**
     * 严重级别
     */
    private Severity severity;

    /**
     * 发现类型
     */
    private FindingType type;

    /**
     * 相关 Trace ID
     */
    private String traceId;

    /**
     * 相关 Span ID
     */
    private String spanId;

    /**
     * 发现时间
     */
    private Instant foundAt;

    /**
     * 证据数据
     */
    private Object evidence;

    // Getters and Setters

    /**
     * 获取发现 ID
     * 
     * @return 发现 ID
     */
    public String getFindingId() {
        return findingId;
    }

    /**
     * 设置发现 ID
     * 
     * @param findingId 发现 ID
     */
    public void setFindingId(String findingId) {
        this.findingId = findingId;
    }

    /**
     * 获取发现标题
     * 
     * @return 发现标题
     */
    public String getTitle() {
        return title;
    }

    /**
     * 设置发现标题
     * 
     * @param title 发现标题
     */
    public void setTitle(String title) {
        this.title = title;
    }

    /**
     * 获取发现描述
     * 
     * @return 发现描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置发现描述
     * 
     * @param description 发现描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取严重级别
     * 
     * @return 严重级别
     */
    public Severity getSeverity() {
        return severity;
    }

    /**
     * 设置严重级别
     * 
     * @param severity 严重级别
     */
    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    /**
     * 获取发现类型
     * 
     * @return 发现类型
     */
    public FindingType getType() {
        return type;
    }

    /**
     * 设置发现类型
     * 
     * @param type 发现类型
     */
    public void setType(FindingType type) {
        this.type = type;
    }

    /**
     * 获取相关 Trace ID
     * 
     * @return 相关 Trace ID
     */
    public String getTraceId() {
        return traceId;
    }

    /**
     * 设置相关 Trace ID
     * 
     * @param traceId 相关 Trace ID
     */
    public void setTraceId(String traceId) {
        this.traceId = traceId;
    }

    /**
     * 设置相关 Span ID
     * 
     * @param spanId 相关 Span ID
     */
    public String getSpanId() {
        return spanId;
    }

    /**
     * 设置相关 Span ID
     * 
     * @param spanId 相关 Span ID
     */
    public void setSpanId(String spanId) {
        this.spanId = spanId;
    }

    /**
     * 获取发现时间
     * 
     * @return 发现时间
     */
    public Instant getFoundAt() {
        return foundAt;
    }

    /**
     * 设置发现时间
     * 
     * @param foundAt 发现时间
     */
    public void setFoundAt(Instant foundAt) {
        this.foundAt = foundAt;
    }

    /**
     * 获取证据数据
     * 
     * @return 证据数据
     */
    public Object getEvidence() {
        return evidence;
    }

    /**
     * 设置证据数据
     * 
     * @param evidence 证据数据
     */
    public void setEvidence(Object evidence) {
        this.evidence = evidence;
    }

    /**
     * 严重级别枚举
     */
    public enum Severity {
        /**
         * 紧急
         */
        CRITICAL,
        /**
         * 高
         */
        HIGH,
        /**
         * 中
         */
        MEDIUM,
        /**
         * 低
         */
        LOW,
        /**
         * 信息
         */
        INFO
    }

    /**
     * 发现类型枚举
     */
    public enum FindingType {
        /**
         * 性能问题
         */
        PERFORMANCE_ISSUE,
        /**
         * 异常错误
         */
        ERROR,
        /**
         * 警告
         */
        WARNING,
        /**
         * 瓶颈
         */
        BOTTLENECK,
        /**
         * 优化机会
         */
        OPTIMIZATION_OPPORTUNITY,
        /**
         * 最佳实践
         */
        BEST_PRACTICE
    }
}
