package com.weiransoft.woagent.business.observability.analysis;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 分析报告
 * 存储大模型分析后的结果
 */
public class AnalysisReport {

    /**
     * 报告 ID
     */
    private String reportId;

    /**
     * 智能体 ID
     */
    private String agentId;

    /**
     * 分析时间
     */
    private Instant analysisTime;

    /**
     * 分析类型
     */
    private AnalysisType type;

    /**
     * 分析摘要
     */
    private String summary;

    /**
     * 发现列表
     */
    private List<Finding> findings;

    /**
     * 性能指标
     */
    private Map<String, Object> metrics;

    /**
     * 建议 ID 列表
     */
    private List<String> recommendations;

    /**
     * 原始分析内容
     */
    private String rawContent;

    /**
     * 创建人 ID
     */
    private String createdBy;

    /**
     * 创建时间
     */
    private Instant createdAt;

    /**
     * 最后更新人 ID
     */
    private String updatedBy;

    /**
     * 最后更新时间
     */
    private Instant updatedAt;

    // Getters and Setters

    /**
     * 获取报告 ID
     * 
     * @return 报告 ID
     */
    public String getReportId() {
        return reportId;
    }

    /**
     * 设置报告 ID
     * 
     * @param reportId 报告 ID
     */
    public void setReportId(String reportId) {
        this.reportId = reportId;
    }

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
     * 获取分析类型
     * 
     * @return 分析类型
     */
    public AnalysisType getType() {
        return type;
    }

    /**
     * 设置分析类型
     * 
     * @param type 分析类型
     */
    public void setType(AnalysisType type) {
        this.type = type;
    }

    /**
     * 获取分析摘要
     * 
     * @return 分析摘要
     */
    public String getSummary() {
        return summary;
    }

    /**
     * 设置分析摘要
     * 
     * @param summary 分析摘要
     */
    public void setSummary(String summary) {
        this.summary = summary;
    }

    /**
     * 获取发现列表
     * 
     * @return 发现列表
     */
    public List<Finding> getFindings() {
        return findings;
    }

    /**
     * 设置发现列表
     * 
     * @param findings 发现列表
     */
    public void setFindings(List<Finding> findings) {
        this.findings = findings;
    }

    /**
     * 获取性能指标
     * 
     * @return 性能指标
     */
    public Map<String, Object> getMetrics() {
        return metrics;
    }

    /**
     * 设置性能指标
     * 
     * @param metrics 性能指标
     */
    public void setMetrics(Map<String, Object> metrics) {
        this.metrics = metrics;
    }

    /**
     * 获取建议 ID 列表
     * 
     * @return 建议 ID 列表
     */
    public List<String> getRecommendations() {
        return recommendations;
    }

    /**
     * 设置建议 ID 列表
     * 
     * @param recommendations 建议 ID 列表
     */
    public void setRecommendations(List<String> recommendations) {
        this.recommendations = recommendations;
    }

    /**
     * 获取原始分析内容
     * 
     * @return 原始分析内容
     */
    public String getRawContent() {
        return rawContent;
    }

    /**
     * 设置原始分析内容
     * 
     * @param rawContent 原始分析内容
     */
    public void setRawContent(String rawContent) {
        this.rawContent = rawContent;
    }

    /**
     * 获取创建人 ID
     * 
     * @return 创建人 ID
     */
    public String getCreatedBy() {
        return createdBy;
    }

    /**
     * 设置创建人 ID
     * 
     * @param createdBy 创建人 ID
     */
    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    /**
     * 获取创建时间
     * 
     * @return 创建时间
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间
     * 
     * @param createdAt 创建时间
     */
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 获取最后更新人 ID
     * 
     * @return 最后更新人 ID
     */
    public String getUpdatedBy() {
        return updatedBy;
    }

    /**
     * 设置最后更新人 ID
     * 
     * @param updatedBy 最后更新人 ID
     */
    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
    }

    /**
     * 获取最后更新时间
     * 
     * @return 最后更新时间
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置最后更新时间
     * 
     * @param updatedAt 最后更新时间
     */
    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
