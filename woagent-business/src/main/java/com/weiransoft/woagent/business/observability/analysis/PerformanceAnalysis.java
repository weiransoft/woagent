package com.weiransoft.woagent.business.observability.analysis;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 性能分析报告
 */
public class PerformanceAnalysis {

    /**
     * 智能体 ID
     */
    private String agentId;

    /**
     * 分析周期
     */
    private Duration period;

    /**
     * 分析时间
     */
    private Instant analysisTime;

    /**
     * 总 Trace 数量
     */
    private Integer totalTraces;

    /**
     * 平均响应时间 (毫秒)
     */
    private Double averageResponseTime;

    /**
     * P95 响应时间 (毫秒)
     */
    private Long p95ResponseTime;

    /**
     * P99 响应时间 (毫秒)
     */
    private Long p99ResponseTime;

    /**
     * 成功率 (百分比)
     */
    private Double successRate;

    /**
     * 错误率 (百分比)
     */
    private Double errorRate;

    /**
     * 平均成本 (元)
     */
    private Double averageCost;

    /**
     * 总 Token 使用量
     */
    private Long totalTokens;

    /**
     * 性能指标详情
     */
    private Map<String, Object> metrics;

    /**
     * 性能趋势
     */
    private List<PerformanceTrendPoint> trendPoints;

    /**
     * 性能瓶颈列表
     */
    private List<PerformanceBottleneck> bottlenecks;

    /**
     * 优化建议列表
     */
    private List<String> optimizationSuggestions;

    // Getters and Setters

    /**
     * 获取智能体 ID
     * 
     * @return 智能体 ID
     */
    public String getAgentId() {
        return agentId;
    }

    /**
     * 设置智能体 ID
     * 
     * @param agentId 智能体 ID
     */
    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    /**
     * 获取分析周期
     * 
     * @return 分析周期
     */
    public Duration getPeriod() {
        return period;
    }

    /**
     * 设置分析周期
     * 
     * @param period 分析周期
     */
    public void setPeriod(Duration period) {
        this.period = period;
    }

    /**
     * 获取分析时间
     * 
     * @return 分析时间
     */
    public Instant getAnalysisTime() {
        return analysisTime;
    }

    /**
     * 设置分析时间
     * 
     * @param analysisTime 分析时间
     */
    public void setAnalysisTime(Instant analysisTime) {
        this.analysisTime = analysisTime;
    }

    /**
     * 获取总 Trace 数量
     * 
     * @return 总 Trace 数量
     */
    public Integer getTotalTraces() {
        return totalTraces;
    }

    /**
     * 设置总 Trace 数量
     * 
     * @param totalTraces 总 Trace 数量
     */
    public void setTotalTraces(Integer totalTraces) {
        this.totalTraces = totalTraces;
    }

    /**
     * 获取平均响应时间
     * 
     * @return 平均响应时间
     */
    public Double getAverageResponseTime() {
        return averageResponseTime;
    }

    /**
     * 设置平均响应时间
     * 
     * @param averageResponseTime 平均响应时间
     */
    public void setAverageResponseTime(Double averageResponseTime) {
        this.averageResponseTime = averageResponseTime;
    }

    /**
     * 获取 P95 响应时间
     * 
     * @return P95 响应时间
     */
    public Long getP95ResponseTime() {
        return p95ResponseTime;
    }

    /**
     * 设置 P95 响应时间
     * 
     * @param p95ResponseTime P95 响应时间
     */
    public void setP95ResponseTime(Long p95ResponseTime) {
        this.p95ResponseTime = p95ResponseTime;
    }

    /**
     * 获取 P99 响应时间
     * 
     * @return P99 响应时间
     */
    public Long getP99ResponseTime() {
        return p99ResponseTime;
    }

    /**
     * 设置 P99 响应时间
     * 
     * @param p99ResponseTime P99 响应时间
     */
    public void setP99ResponseTime(Long p99ResponseTime) {
        this.p99ResponseTime = p99ResponseTime;
    }

    /**
     * 获取成功率
     * 
     * @return 成功率
     */
    public Double getSuccessRate() {
        return successRate;
    }

    /**
     * 设置成功率
     * 
     * @param successRate 成功率
     */
    public void setSuccessRate(Double successRate) {
        this.successRate = successRate;
    }

    /**
     * 获取错误率
     * 
     * @return 错误率
     */
    public Double getErrorRate() {
        return errorRate;
    }

    /**
     * 设置错误率
     * 
     * @param errorRate 错误率
     */
    public void setErrorRate(Double errorRate) {
        this.errorRate = errorRate;
    }

    /**
     * 获取平均成本
     * 
     * @return 平均成本
     */
    public Double getAverageCost() {
        return averageCost;
    }

    /**
     * 设置平均成本
     * 
     * @param averageCost 平均成本
     */
    public void setAverageCost(Double averageCost) {
        this.averageCost = averageCost;
    }

    /**
     * 获取总 Token 使用量
     * 
     * @return 总 Token 使用量
     */
    public Long getTotalTokens() {
        return totalTokens;
    }

    /**
     * 设置总 Token 使用量
     * 
     * @param totalTokens 总 Token 使用量
     */
    public void setTotalTokens(Long totalTokens) {
        this.totalTokens = totalTokens;
    }

    /**
     * 获取性能指标详情
     * 
     * @return 性能指标详情
     */
    public Map<String, Object> getMetrics() {
        return metrics;
    }

    /**
     * 设置性能指标详情
     * 
     * @param metrics 性能指标详情
     */
    public void setMetrics(Map<String, Object> metrics) {
        this.metrics = metrics;
    }

    /**
     * 获取性能趋势
     * 
     * @return 性能趋势
     */
    public List<PerformanceTrendPoint> getTrendPoints() {
        return trendPoints;
    }

    /**
     * 设置性能趋势
     * 
     * @param trendPoints 性能趋势
     */
    public void setTrendPoints(List<PerformanceTrendPoint> trendPoints) {
        this.trendPoints = trendPoints;
    }

    /**
     * 获取性能瓶颈列表
     * 
     * @return 性能瓶颈列表
     */
    public List<PerformanceBottleneck> getBottlenecks() {
        return bottlenecks;
    }

    /**
     * 设置性能瓶颈列表
     * 
     * @param bottlenecks 性能瓶颈列表
     */
    public void setBottlenecks(List<PerformanceBottleneck> bottlenecks) {
        this.bottlenecks = bottlenecks;
    }

    /**
     * 获取优化建议列表
     * 
     * @return 优化建议列表
     */
    public List<String> getOptimizationSuggestions() {
        return optimizationSuggestions;
    }

    /**
     * 设置优化建议列表
     * 
     * @param optimizationSuggestions 优化建议列表
     */
    public void setOptimizationSuggestions(List<String> optimizationSuggestions) {
        this.optimizationSuggestions = optimizationSuggestions;
    }

    /**
     * 性能趋势点
     */
    public static class PerformanceTrendPoint {
        /**
         * 时间点
         */
        private Instant timestamp;

        /**
         * 响应时间
         */
        private Double responseTime;

        /**
         * 成功率
         */
        private Double successRate;

        /**
         * 请求量
         */
        private Integer requestCount;

        // Getters and Setters
        public Instant getTimestamp() {
            return timestamp;
        }

        public void setTimestamp(Instant timestamp) {
            this.timestamp = timestamp;
        }

        public Double getResponseTime() {
            return responseTime;
        }

        public void setResponseTime(Double responseTime) {
            this.responseTime = responseTime;
        }

        public Double getSuccessRate() {
            return successRate;
        }

        public void setSuccessRate(Double successRate) {
            this.successRate = successRate;
        }

        public Integer getRequestCount() {
            return requestCount;
        }

        public void setRequestCount(Integer requestCount) {
            this.requestCount = requestCount;
        }
    }

    /**
     * 性能瓶颈
     */
    public static class PerformanceBottleneck {
        /**
         * 瓶颈描述
         */
        private String description;

        /**
         * 影响程度
         */
        private String impactLevel;

        /**
         * 相关组件
         */
        private String component;

        /**
         * 优化建议
         */
        private String suggestion;

        // Getters and Setters
        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public String getImpactLevel() {
            return impactLevel;
        }

        public void setImpactLevel(String impactLevel) {
            this.impactLevel = impactLevel;
        }

        public String getComponent() {
            return component;
        }

        public void setComponent(String component) {
            this.component = component;
        }

        public String getSuggestion() {
            return suggestion;
        }

        public void setSuggestion(String suggestion) {
            this.suggestion = suggestion;
        }
    }
}
