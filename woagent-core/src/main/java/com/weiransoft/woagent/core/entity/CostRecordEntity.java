package com.weiransoft.woagent.core.entity;

import com.weiransoft.woagent.core.cost.enums.BillingMode;
import com.weiransoft.woagent.core.cost.enums.Currency;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 成本记录实体
 * 存储 AI 服务的成本使用记录
 * 
 * 用于：
 * - 成本跟踪
 * - 预算管理
 * - 使用统计
 */
@Entity
@Table(name = "cost_records", indexes = {
    @Index(name = "idx_cost_session", columnList = "session_id"),
    @Index(name = "idx_cost_provider", columnList = "provider_name"),
    @Index(name = "idx_cost_model", columnList = "model_name"),
    @Index(name = "idx_cost_created_at", columnList = "created_at")
})
public class CostRecordEntity {

    /**
     * 记录 ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    /**
     * 会话 ID
     */
    @Column(name = "session_id", length = 36, nullable = false)
    private String sessionId;

    /**
     * 供应商名称
     */
    @Column(name = "provider_name", length = 50, nullable = false)
    private String providerName;

    /**
     * 模型名称
     */
    @Column(name = "model_name", length = 100, nullable = false)
    private String modelName;

    /**
     * 计费模式
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "billing_mode", length = 20, nullable = false)
    private BillingMode billingMode;

    /**
     * 输入 token 数量
     */
    @Column(name = "input_tokens")
    private Integer inputTokens;

    /**
     * 输出 token 数量
     */
    @Column(name = "output_tokens")
    private Integer outputTokens;

    /**
     * 总 token 数量
     */
    @Column(name = "total_tokens")
    private Integer totalTokens;

    /**
     * 输入 token 单价
     */
    @Column(name = "input_token_price", precision = 10)
    private BigDecimal inputTokenPrice;

    /**
     * 输出 token 单价
     */
    @Column(name = "output_token_price", precision = 10)
    private BigDecimal outputTokenPrice;

    /**
     * 输入成本
     */
    @Column(name = "input_cost", precision = 10)
    private BigDecimal inputCost;

    /**
     * 输出成本
     */
    @Column(name = "output_cost", precision = 10)
    private BigDecimal outputCost;

    /**
     * 总成本
     */
    @Column(name = "total_cost", precision = 10)
    private BigDecimal totalCost;

    /**
     * 货币类型
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "currency", length = 10, nullable = false)
    private Currency currency;

    /**
     * 请求时间
     */
    @Column(name = "request_time")
    private LocalDateTime requestTime;

    /**
     * 响应时间
     */
    @Column(name = "response_time")
    private LocalDateTime responseTime;

    /**
     * 响应时间（毫秒）
     */
    @Column(name = "response_time_ms")
    private Long responseTimeMs;

    /**
     * 是否成功
     */
    @Column(name = "success")
    private Boolean success;

    /**
     * 错误信息
     */
    @Column(name = "error_message", length = 500)
    private String errorMessage;

    /**
     * 扩展信息（JSON 格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * 默认构造函数
     */
    public CostRecordEntity() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        this.success = true;
    }

    /**
     * 带参数的构造函数
     */
    public CostRecordEntity(String id, String sessionId, String providerName, String modelName) {
        this();
        this.id = id;
        this.sessionId = sessionId;
        this.providerName = providerName;
        this.modelName = modelName;
    }

    // Getter 和 Setter 方法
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

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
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
}