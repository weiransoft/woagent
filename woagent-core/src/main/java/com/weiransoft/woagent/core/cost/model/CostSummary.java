package com.weiransoft.woagent.core.cost.model;

import com.weiransoft.woagent.core.cost.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 成本汇总
 * 提供成本汇总信息
 */
public class CostSummary {
    
    /**
     * 生成时间
     */
    private LocalDateTime generatedAt;
    
    /**
     * 货币类型
     */
    private Currency currency;
    
    /**
     * 每日成本
     */
    private BigDecimal dailyCost;
    
    /**
     * 每日预算限额
     */
    private BigDecimal dailyLimit;
    
    /**
     * 每月成本
     */
    private BigDecimal monthlyCost;
    
    /**
     * 每月预算限额
     */
    private BigDecimal monthlyLimit;
    
    /**
     * 总输入 token 数量
     */
    private Integer totalInputTokens;
    
    /**
     * 总输出 token 数量
     */
    private Integer totalOutputTokens;
    
    /**
     * 总 token 数量
     */
    private Integer totalTokens;
    
    /**
     * 总请求数
     */
    private Integer totalRequests;
    
    /**
     * 模型统计列表
     */
    private List<ModelStats> modelStats;
    
    /**
     * 默认构造函数
     */
    public CostSummary() {
        this.totalInputTokens = 0;
        this.totalOutputTokens = 0;
        this.totalTokens = 0;
        this.totalRequests = 0;
    }
    
    /**
     * 计算每日预算使用率
     * @return 使用率（百分比）
     */
    public Double getDailyUsagePercentage() {
        if (dailyLimit == null || dailyLimit.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return dailyCost.divide(dailyLimit, 4, java.math.RoundingMode.HALF_UP)
            .multiply(new BigDecimal(100))
            .doubleValue();
    }
    
    /**
     * 计算每月预算使用率
     * @return 使用率（百分比）
     */
    public Double getMonthlyUsagePercentage() {
        if (monthlyLimit == null || monthlyLimit.compareTo(BigDecimal.ZERO) == 0) {
            return null;
        }
        return monthlyCost.divide(monthlyLimit, 4, java.math.RoundingMode.HALF_UP)
            .multiply(new BigDecimal(100))
            .doubleValue();
    }
    
    /**
     * 计算平均每次请求的 token 数量
     * @return 平均 token 数量
     */
    public Double getAverageTokensPerRequest() {
        if (totalRequests == null || totalRequests == 0) {
            return null;
        }
        return ((double) totalTokens) / totalRequests;
    }
    
    /**
     * 计算平均每次请求的成本
     * @return 平均成本
     */
    public BigDecimal getAverageCostPerRequest() {
        if (totalRequests == null || totalRequests == 0) {
            return null;
        }
        BigDecimal totalCost = dailyCost != null ? dailyCost : monthlyCost;
        if (totalCost == null) {
            return null;
        }
        return totalCost.divide(new BigDecimal(totalRequests), 6, java.math.RoundingMode.HALF_UP);
    }
    
    // Getter 和 Setter 方法
    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }
    
    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }
    
    public Currency getCurrency() {
        return currency;
    }
    
    public void setCurrency(Currency currency) {
        this.currency = currency;
    }
    
    public BigDecimal getDailyCost() {
        return dailyCost;
    }
    
    public void setDailyCost(BigDecimal dailyCost) {
        this.dailyCost = dailyCost;
    }
    
    public BigDecimal getDailyLimit() {
        return dailyLimit;
    }
    
    public void setDailyLimit(BigDecimal dailyLimit) {
        this.dailyLimit = dailyLimit;
    }
    
    public BigDecimal getMonthlyCost() {
        return monthlyCost;
    }
    
    public void setMonthlyCost(BigDecimal monthlyCost) {
        this.monthlyCost = monthlyCost;
    }
    
    public BigDecimal getMonthlyLimit() {
        return monthlyLimit;
    }
    
    public void setMonthlyLimit(BigDecimal monthlyLimit) {
        this.monthlyLimit = monthlyLimit;
    }
    
    public Integer getTotalInputTokens() {
        return totalInputTokens;
    }
    
    public void setTotalInputTokens(Integer totalInputTokens) {
        this.totalInputTokens = totalInputTokens;
    }
    
    public Integer getTotalOutputTokens() {
        return totalOutputTokens;
    }
    
    public void setTotalOutputTokens(Integer totalOutputTokens) {
        this.totalOutputTokens = totalOutputTokens;
    }
    
    public Integer getTotalTokens() {
        return totalTokens;
    }
    
    public void setTotalTokens(Integer totalTokens) {
        this.totalTokens = totalTokens;
    }
    
    public Integer getTotalRequests() {
        return totalRequests;
    }
    
    public void setTotalRequests(Integer totalRequests) {
        this.totalRequests = totalRequests;
    }
    
    public List<ModelStats> getModelStats() {
        return modelStats;
    }
    
    public void setModelStats(List<ModelStats> modelStats) {
        this.modelStats = modelStats;
    }
}
