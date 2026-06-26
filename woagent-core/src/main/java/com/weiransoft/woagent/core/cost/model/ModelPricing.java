package com.weiransoft.woagent.core.cost.model;

import java.math.BigDecimal;

public class ModelPricing {
    
    private BigDecimal inputTokenPrice;
    private BigDecimal outputTokenPrice;
    private BigDecimal requestPrice;
    private Boolean enabled;
    
    public ModelPricing() {
        this.enabled = true;
    }
    
    public ModelPricing(BigDecimal inputTokenPrice, BigDecimal outputTokenPrice, BigDecimal requestPrice) {
        this();
        this.inputTokenPrice = inputTokenPrice;
        this.outputTokenPrice = outputTokenPrice;
        this.requestPrice = requestPrice;
    }
    
    public BigDecimal calculateInputCost(int inputTokens) {
        if (inputTokenPrice == null || inputTokens <= 0) {
            return BigDecimal.ZERO;
        }
        return inputTokenPrice
            .multiply(new BigDecimal(inputTokens))
            .divide(new BigDecimal(1000), 6, java.math.RoundingMode.HALF_UP);
    }
    
    public BigDecimal calculateOutputCost(int outputTokens) {
        if (outputTokenPrice == null || outputTokens <= 0) {
            return BigDecimal.ZERO;
        }
        return outputTokenPrice
            .multiply(new BigDecimal(outputTokens))
            .divide(new BigDecimal(1000), 6, java.math.RoundingMode.HALF_UP);
    }
    
    public BigDecimal calculateTotalCost(int inputTokens, int outputTokens) {
        return calculateInputCost(inputTokens).add(calculateOutputCost(outputTokens));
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
    
    public Boolean getEnabled() {
        return enabled;
    }
    
    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }
}
