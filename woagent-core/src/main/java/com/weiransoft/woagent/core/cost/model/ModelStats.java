package com.weiransoft.woagent.core.cost.model;

import java.math.BigDecimal;

/**
 * 模型统计
 * 提供特定模型的使用统计信息
 */
public class ModelStats {
    
    /**
     * 模型名称
     */
    private String modelName;
    
    /**
     * 请求次数
     */
    private Integer requestCount;
    
    /**
     * 输入 token 总数
     */
    private Integer inputTokens;
    
    /**
     * 输出 token 总数
     */
    private Integer outputTokens;
    
    /**
     * 总 token 数量
     */
    private Integer totalTokens;
    
    /**
     * 总成本
     */
    private BigDecimal totalCost;
    
    /**
     * 平均每次请求的 token 数量
     */
    private Double averageTokensPerRequest;
    
    /**
     * 平均每次请求的成本
     */
    private BigDecimal averageCostPerRequest;
    
    /**
     * 默认构造函数
     */
    public ModelStats() {
        this.requestCount = 0;
        this.inputTokens = 0;
        this.outputTokens = 0;
        this.totalTokens = 0;
        this.totalCost = BigDecimal.ZERO;
    }
    
    /**
     * 计算总 token 数量
     */
    public void calculateTotalTokens() {
        if (inputTokens != null && outputTokens != null) {
            this.totalTokens = inputTokens + outputTokens;
        }
    }
    
    /**
     * 计算平均每次请求的 token 数量
     */
    public void calculateAverageTokensPerRequest() {
        if (requestCount != null && requestCount > 0 && totalTokens != null) {
            this.averageTokensPerRequest = ((double) totalTokens) / requestCount;
        }
    }
    
    /**
     * 计算平均每次请求的成本
     */
    public void calculateAverageCostPerRequest() {
        if (requestCount != null && requestCount > 0 && totalCost != null) {
            this.averageCostPerRequest = totalCost.divide(
                new BigDecimal(requestCount), 
                6, 
                java.math.RoundingMode.HALF_UP
            );
        }
    }
    
    /**
     * 计算所有统计指标
     */
    public void calculateAll() {
        calculateTotalTokens();
        calculateAverageTokensPerRequest();
        calculateAverageCostPerRequest();
    }
    
    // Getter 和 Setter 方法
    public String getModelName() {
        return modelName;
    }
    
    public void setModelName(String modelName) {
        this.modelName = modelName;
    }
    
    public Integer getRequestCount() {
        return requestCount;
    }
    
    public void setRequestCount(Integer requestCount) {
        this.requestCount = requestCount;
    }
    
    public Integer getInputTokens() {
        return inputTokens;
    }
    
    public void setInputTokens(Integer inputTokens) {
        this.inputTokens = inputTokens;
    }
    
    public Integer getOutputTokens() {
        return outputTokens;
    }
    
    public void setOutputTokens(Integer outputTokens) {
        this.outputTokens = outputTokens;
    }
    
    public Integer getTotalTokens() {
        return totalTokens;
    }
    
    public void setTotalTokens(Integer totalTokens) {
        this.totalTokens = totalTokens;
    }
    
    public BigDecimal getTotalCost() {
        return totalCost;
    }
    
    public void setTotalCost(BigDecimal totalCost) {
        this.totalCost = totalCost;
    }
    
    public Double getAverageTokensPerRequest() {
        return averageTokensPerRequest;
    }
    
    public void setAverageTokensPerRequest(Double averageTokensPerRequest) {
        this.averageTokensPerRequest = averageTokensPerRequest;
    }
    
    public BigDecimal getAverageCostPerRequest() {
        return averageCostPerRequest;
    }
    
    public void setAverageCostPerRequest(BigDecimal averageCostPerRequest) {
        this.averageCostPerRequest = averageCostPerRequest;
    }
}
