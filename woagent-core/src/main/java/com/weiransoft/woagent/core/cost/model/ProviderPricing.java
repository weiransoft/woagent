package com.weiransoft.woagent.core.cost.model;

import com.weiransoft.woagent.core.cost.enums.BillingMode;
import com.weiransoft.woagent.core.cost.enums.Currency;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 供应商定价配置
 * 定义供应商的计费模式和价格信息
 * 
 * 支持的计费模式：
 * - TOKEN_BASED: 按 token 计费
 * - REQUEST_BASED: 按请求次数计费
 * - MONTHLY_SUBSCRIPTION: 包月计费
 * - HYBRID: 混合计费
 */
public class ProviderPricing {
    
    private static final Logger logger = LoggerFactory.getLogger(ProviderPricing.class);
    
    private String providerName;
    private BillingMode billingMode;
    private Currency currency;
    private BigDecimal inputTokenPrice;
    private BigDecimal outputTokenPrice;
    private BigDecimal requestPrice;
    private BigDecimal monthlyPrice;
    private Integer monthlyTokenLimit;
    private BigDecimal overageTokenPrice;
    private Map<String, ModelPricing> modelPricing;
    private Boolean enabled;
    private Integer priority;
    
    public ProviderPricing() {
        this.enabled = true;
        this.priority = 100;
    }
    
    /**
     * 获取指定模型的定价配置
     * 
     * 如果找不到特定模型的定价配置，返回使用供应商默认价格的配置
     * 并记录警告日志
     * 
     * @param modelName 模型名称
     * @return 模型定价配置
     */
    public ModelPricing getModelPricing(String modelName) {
        if (modelPricing != null && modelPricing.containsKey(modelName)) {
            return modelPricing.get(modelName);
        }
        
        logger.warn("模型定价配置缺失: provider={}, model={}, 使用供应商默认价格", 
            providerName, modelName);
        
        return new ModelPricing(inputTokenPrice, outputTokenPrice, requestPrice);
    }
    
    /**
     * 计算成本
     * 
     * 根据计费模式和 token 数量计算成本
     * 
     * @param modelName 模型名称
     * @param inputTokens 输入 token 数量
     * @param outputTokens 输出 token 数量
     * @return 成本金额
     */
    public BigDecimal calculateCost(String modelName, int inputTokens, int outputTokens) {
        ModelPricing pricing = getModelPricing(modelName);
        
        BigDecimal cost;
        switch (billingMode) {
            case TOKEN_BASED:
                cost = calculateTokenBasedCost(pricing, inputTokens, outputTokens);
                break;
            case REQUEST_BASED:
                cost = pricing.getRequestPrice() != null ? pricing.getRequestPrice() : BigDecimal.ZERO;
                break;
            case MONTHLY_SUBSCRIPTION:
                cost = BigDecimal.ZERO;
                break;
            case HYBRID:
                cost = calculateHybridCost(pricing, inputTokens, outputTokens);
                break;
            default:
                logger.error("不支持的计费模式: provider={}, billingMode={}", providerName, billingMode);
                throw new IllegalArgumentException("Unsupported billing mode: " + billingMode);
        }
        
        logger.debug("成本计算完成: provider={}, model={}, billingMode={}, cost={}", 
            providerName, modelName, billingMode, cost);
        
        return cost;
    }
    
    /**
     * 计算基于 token 的成本
     * 
     * @param pricing 模型定价配置
     * @param inputTokens 输入 token 数量
     * @param outputTokens 输出 token 数量
     * @return 成本金额
     */
    private BigDecimal calculateTokenBasedCost(ModelPricing pricing, int inputTokens, int outputTokens) {
        if (pricing.getInputTokenPrice() == null || pricing.getOutputTokenPrice() == null) {
            logger.warn("token 价格配置缺失: provider={}, inputPrice={}, outputPrice={}", 
                providerName, pricing.getInputTokenPrice(), pricing.getOutputTokenPrice());
            return BigDecimal.ZERO;
        }
        
        BigDecimal inputCost = pricing.getInputTokenPrice()
            .multiply(new BigDecimal(inputTokens))
            .divide(new BigDecimal(1000), 6, java.math.RoundingMode.HALF_UP);
        
        BigDecimal outputCost = pricing.getOutputTokenPrice()
            .multiply(new BigDecimal(outputTokens))
            .divide(new BigDecimal(1000), 6, java.math.RoundingMode.HALF_UP);
        
        return inputCost.add(outputCost);
    }
    
    /**
     * 计算混合计费成本
     * 
     * @param pricing 模型定价配置
     * @param inputTokens 输入 token 数量
     * @param outputTokens 输出 token 数量
     * @return 成本金额
     */
    private BigDecimal calculateHybridCost(ModelPricing pricing, int inputTokens, int outputTokens) {
        BigDecimal tokenCost = calculateTokenBasedCost(pricing, inputTokens, outputTokens);
        BigDecimal requestCost = pricing.getRequestPrice() != null ? pricing.getRequestPrice() : BigDecimal.ZERO;
        return tokenCost.add(requestCost);
    }
    
    public String getProviderName() {
        return providerName;
    }
    
    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }
    
    public BillingMode getBillingMode() {
        return billingMode;
    }
    
    public void setBillingMode(BillingMode billingMode) {
        this.billingMode = billingMode;
    }
    
    public Currency getCurrency() {
        return currency;
    }
    
    public void setCurrency(Currency currency) {
        this.currency = currency;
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
    
    public BigDecimal getRequestPrice() {
        return requestPrice;
    }
    
    public void setRequestPrice(BigDecimal requestPrice) {
        this.requestPrice = requestPrice;
    }
    
    public BigDecimal getMonthlyPrice() {
        return monthlyPrice;
    }
    
    public void setMonthlyPrice(BigDecimal monthlyPrice) {
        this.monthlyPrice = monthlyPrice;
    }
    
    public Integer getMonthlyTokenLimit() {
        return monthlyTokenLimit;
    }
    
    public void setMonthlyTokenLimit(Integer monthlyTokenLimit) {
        this.monthlyTokenLimit = monthlyTokenLimit;
    }
    
    public BigDecimal getOverageTokenPrice() {
        return overageTokenPrice;
    }
    
    public void setOverageTokenPrice(BigDecimal overageTokenPrice) {
        this.overageTokenPrice = overageTokenPrice;
    }
    
    public Map<String, ModelPricing> getModelPricing() {
        return modelPricing;
    }
    
    public void setModelPricing(Map<String, ModelPricing> modelPricing) {
        this.modelPricing = modelPricing;
    }
    
    public Boolean getEnabled() {
        return enabled;
    }
    
    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }
    
    public Integer getPriority() {
        return priority;
    }
    
    public void setPriority(Integer priority) {
        this.priority = priority;
    }
}
