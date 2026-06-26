package com.weiransoft.woagent.core.cost.model;

import com.weiransoft.woagent.core.cost.enums.Currency;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 预算配置
 * 定义成本预算限制和警告阈值
 */
public class BudgetConfig {
    
    /**
     * 预算 ID
     */
    private String id;
    
    /**
     * 预算名称
     */
    private String name;
    
    /**
     * 货币类型
     */
    private Currency currency;
    
    /**
     * 每日预算限额
     */
    private BigDecimal dailyLimit;
    
    /**
     * 每月预算限额
     */
    private BigDecimal monthlyLimit;
    
    /**
     * 每日调用次数限制
     */
    private Integer dailyCallLimit;
    
    /**
     * 警告阈值（百分比）
     */
    private Double warningThreshold;
    
    /**
     * 是否允许超出预算
     */
    private Boolean allowOverride;
    
    /**
     * 是否启用自动切换供应商
     */
    private Boolean autoSwitchProvider;
    
    /**
     * 备选供应商列表（按优先级排序）
     */
    private java.util.List<String> fallbackProviders;
    
    /**
     * 是否启用
     */
    private Boolean enabled;
    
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
    public BudgetConfig() {
        this.enabled = true;
        this.allowOverride = false;
        this.autoSwitchProvider = true;
        this.warningThreshold = 80.0;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }
    
    /**
     * 检查是否超出每日预算
     * @param currentDailyCost 当前每日成本
     * @param estimatedCost 预估成本
     * @return 是否超出
     */
    public boolean isDailyBudgetExceeded(BigDecimal currentDailyCost, BigDecimal estimatedCost) {
        if (dailyLimit == null || allowOverride) {
            return false;
        }
        return currentDailyCost.add(estimatedCost).compareTo(dailyLimit) > 0;
    }
    
    /**
     * 检查是否超出每日调用次数限制
     * @param currentDailyCalls 当前每日调用次数
     * @return 是否超出
     */
    public boolean isDailyCallLimitExceeded(int currentDailyCalls) {
        if (dailyCallLimit == null || allowOverride) {
            return false;
        }
        return currentDailyCalls >= dailyCallLimit;
    }
    
    /**
     * 检查是否接近每日预算警告阈值
     * @param currentDailyCost 当前每日成本
     * @param estimatedCost 预估成本
     * @return 是否接近警告阈值
     */
    public boolean isNearDailyWarningThreshold(BigDecimal currentDailyCost, BigDecimal estimatedCost) {
        if (dailyLimit == null || warningThreshold == null) {
            return false;
        }
        BigDecimal threshold = dailyLimit.multiply(new BigDecimal(warningThreshold / 100.0));
        return currentDailyCost.add(estimatedCost).compareTo(threshold) > 0;
    }
    
    /**
     * 检查是否接近每日调用次数警告阈值
     * @param currentDailyCalls 当前每日调用次数
     * @return 是否接近警告阈值
     */
    public boolean isNearDailyCallWarningThreshold(int currentDailyCalls) {
        if (dailyCallLimit == null || warningThreshold == null) {
            return false;
        }
        int threshold = (int) (dailyCallLimit * (warningThreshold / 100.0));
        return currentDailyCalls >= threshold;
    }
    
    /**
     * 检查是否超出每月预算
     * @param currentMonthlyCost 当前每月成本
     * @param estimatedCost 预估成本
     * @return 是否超出
     */
    public boolean isMonthlyBudgetExceeded(BigDecimal currentMonthlyCost, BigDecimal estimatedCost) {
        if (monthlyLimit == null || allowOverride) {
            return false;
        }
        return currentMonthlyCost.add(estimatedCost).compareTo(monthlyLimit) > 0;
    }
    
    /**
     * 检查是否接近每月预算警告阈值
     * @param currentMonthlyCost 当前每月成本
     * @param estimatedCost 预估成本
     * @return 是否接近警告阈值
     */
    public boolean isNearMonthlyWarningThreshold(BigDecimal currentMonthlyCost, BigDecimal estimatedCost) {
        if (monthlyLimit == null || warningThreshold == null) {
            return false;
        }
        BigDecimal threshold = monthlyLimit.multiply(new BigDecimal(warningThreshold / 100.0));
        return currentMonthlyCost.add(estimatedCost).compareTo(threshold) > 0;
    }
    
    /**
     * 获取下一个备选供应商
     * @param currentProvider 当前供应商
     * @return 备选供应商名称
     */
    public String getNextFallbackProvider(String currentProvider) {
        if (fallbackProviders == null || fallbackProviders.isEmpty()) {
            return null;
        }
        for (String provider : fallbackProviders) {
            if (!provider.equals(currentProvider)) {
                return provider;
            }
        }
        return null;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public Currency getCurrency() {
        return currency;
    }

    public void setCurrency(Currency currency) {
        this.currency = currency;
    }

    public BigDecimal getDailyLimit() {
        return dailyLimit;
    }

    public void setDailyLimit(BigDecimal dailyLimit) {
        this.dailyLimit = dailyLimit;
    }

    public BigDecimal getMonthlyLimit() {
        return monthlyLimit;
    }

    public void setMonthlyLimit(BigDecimal monthlyLimit) {
        this.monthlyLimit = monthlyLimit;
    }

    public Integer getDailyCallLimit() {
        return dailyCallLimit;
    }

    public void setDailyCallLimit(Integer dailyCallLimit) {
        this.dailyCallLimit = dailyCallLimit;
    }

    public Double getWarningThreshold() {
        return warningThreshold;
    }

    public void setWarningThreshold(Double warningThreshold) {
        this.warningThreshold = warningThreshold;
    }

    public Boolean getAllowOverride() {
        return allowOverride;
    }

    public void setAllowOverride(Boolean allowOverride) {
        this.allowOverride = allowOverride;
    }

    public Boolean getAutoSwitchProvider() {
        return autoSwitchProvider;
    }

    public void setAutoSwitchProvider(Boolean autoSwitchProvider) {
        this.autoSwitchProvider = autoSwitchProvider;
    }

    public java.util.List<String> getFallbackProviders() {
        return fallbackProviders;
    }

    public void setFallbackProviders(java.util.List<String> fallbackProviders) {
        this.fallbackProviders = fallbackProviders;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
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
