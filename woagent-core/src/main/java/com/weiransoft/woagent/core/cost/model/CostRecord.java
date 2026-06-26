package com.weiransoft.woagent.core.cost.model;

import com.weiransoft.woagent.core.cost.enums.BillingMode;
import com.weiransoft.woagent.core.cost.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 成本记录实体
 * 记录每次 API 调用的详细成本信息
 */
public class CostRecord {
    
    /**
     * 记录 ID
     */
    private String id;
    
    /**
     * 会话 ID
     */
    private String sessionId;
    
    /**
     * 供应商名称
     */
    private String providerName;
    
    /**
     * 模型名称
     */
    private String modelName;
    
    /**
     * 计费模式
     */
    private BillingMode billingMode;
    
    /**
     * 输入 token 数量
     */
    private Integer inputTokens;
    
    /**
     * 输出 token 数量
     */
    private Integer outputTokens;
    
    /**
     * 总 token 数量
     */
    private Integer totalTokens;
    
    /**
     * 输入 token 单价
     */
    private BigDecimal inputTokenPrice;
    
    /**
     * 输出 token 单价
     */
    private BigDecimal outputTokenPrice;
    
    /**
     * 输入成本
     */
    private BigDecimal inputCost;
    
    /**
     * 输出成本
     */
    private BigDecimal outputCost;
    
    /**
     * 总成本
     */
    private BigDecimal totalCost;
    
    /**
     * 货币类型
     */
    private Currency currency;
    
    /**
     * 请求时间
     */
    private LocalDateTime requestTime;
    
    /**
     * 响应时间
     */
    private LocalDateTime responseTime;
    
    /**
     * 响应时间（毫秒）
     */
    private Long responseTimeMs;
    
    /**
     * 是否成功
     */
    private Boolean success;
    
    /**
     * 错误信息
     */
    private String errorMessage;
    
    /**
     * 扩展信息
     */
    private Map<String, Object> metadata;
    
    /**
     * 创建时间
     */
    private LocalDateTime createdAt;
    
    /**
     * 更新时间
     */
    private LocalDateTime updatedAt;
    
    /**
     * 默认构造函数
     */
    public CostRecord() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
    
    /**
     * 带参数的构造函数
     */
    public CostRecord(String id, String sessionId, String providerName, String modelName) {
        this();
        this.id = id;
        this.sessionId = sessionId;
        this.providerName = providerName;
        this.modelName = modelName;
    }
    
    /**
     * 计算总成本
     */
    public void calculateTotalCost() {
        if (inputCost != null && outputCost != null) {
            this.totalCost = inputCost.add(outputCost);
        }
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
     * 计算响应时间
     */
    public void calculateResponseTime() {
        if (requestTime != null && responseTime != null) {
            this.responseTimeMs = java.time.Duration.between(requestTime, responseTime).toMillis();
        }
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSessionId() {
        return sessionId;
    }

    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
    }

    public String getProviderName() {
        return providerName;
    }

    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    public String getModelName() {
        return modelName;
    }

    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    public BillingMode getBillingMode() {
        return billingMode;
    }

    public void setBillingMode(BillingMode billingMode) {
        this.billingMode = billingMode;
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

    public BigDecimal getInputTokenPrice() {
        return inputTokenPrice;
    }

    public void setInputTokenPrice(BigDecimal inputTokenPrice) {
        this.inputTokenPrice = inputTokenPrice;
    }

    public BigDecimal getOutputTokenPrice() {
        return outputTokenPrice;
    }

    public void setOutputTokenPrice(BigDecimal outputTokenPrice) {
        this.outputTokenPrice = outputTokenPrice;
    }

    public BigDecimal getInputCost() {
        return inputCost;
    }

    public void setInputCost(BigDecimal inputCost) {
        this.inputCost = inputCost;
    }

    public BigDecimal getOutputCost() {
        return outputCost;
    }

    public void setOutputCost(BigDecimal outputCost) {
        this.outputCost = outputCost;
    }

    public BigDecimal getTotalCost() {
        return totalCost;
    }

    public void setTotalCost(BigDecimal totalCost) {
        this.totalCost = totalCost;
    }

    public Currency getCurrency() {
        return currency;
    }

    public void setCurrency(Currency currency) {
        this.currency = currency;
    }

    public LocalDateTime getRequestTime() {
        return requestTime;
    }

    public void setRequestTime(LocalDateTime requestTime) {
        this.requestTime = requestTime;
    }

    public LocalDateTime getResponseTime() {
        return responseTime;
    }

    public void setResponseTime(LocalDateTime responseTime) {
        this.responseTime = responseTime;
    }

    public Long getResponseTimeMs() {
        return responseTimeMs;
    }

    public void setResponseTimeMs(Long responseTimeMs) {
        this.responseTimeMs = responseTimeMs;
    }

    public Boolean getSuccess() {
        return success;
    }

    public void setSuccess(Boolean success) {
        this.success = success;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
