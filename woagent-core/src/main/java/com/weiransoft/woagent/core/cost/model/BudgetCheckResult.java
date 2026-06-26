package com.weiransoft.woagent.core.cost.model;

/**
 * 预算检查结果
 * 表示预算检查的结果状态
 */
public class BudgetCheckResult {
    
    /**
     * 检查结果状态
     */
    public enum Status {
        /**
         * 允许请求
         */
        ALLOWED,
        
        /**
         * 允许请求但发出警告
         */
        WARNING,
        
        /**
         * 拒绝请求，超出预算
         */
        EXCEEDED,
        
        /**
         * 成本跟踪未启用
         */
        DISABLED
    }
    
    /**
     * 状态
     */
    private Status status;
    
    /**
     * 当前每日成本
     */
    private java.math.BigDecimal currentDailyCost;
    
    /**
     * 当前每月成本
     */
    private java.math.BigDecimal currentMonthlyCost;
    
    /**
     * 每日预算限额
     */
    private java.math.BigDecimal dailyLimit;
    
    /**
     * 每月预算限额
     */
    private java.math.BigDecimal monthlyLimit;
    
    /**
     * 预估成本
     */
    private java.math.BigDecimal estimatedCost;
    
    /**
     * 警告消息
     */
    private String warningMessage;
    
    /**
     * 建议的备选供应商
     */
    private String suggestedProvider;
    
    /**
     * 是否需要切换供应商
     */
    private Boolean shouldSwitchProvider;
    
    /**
     * 默认构造函数
     */
    public BudgetCheckResult() {
        this.status = Status.ALLOWED;
        this.shouldSwitchProvider = false;
    }
    
    /**
     * 创建允许的结果
     */
    public static BudgetCheckResult allowed() {
        return new BudgetCheckResult();
    }
    
    /**
     * 创建警告的结果
     */
    public static BudgetCheckResult warning(String message) {
        BudgetCheckResult result = new BudgetCheckResult();
        result.setStatus(Status.WARNING);
        result.setWarningMessage(message);
        return result;
    }
    
    /**
     * 创建超出预算的结果
     */
    public static BudgetCheckResult exceeded(String message, String suggestedProvider) {
        BudgetCheckResult result = new BudgetCheckResult();
        result.setStatus(Status.EXCEEDED);
        result.setWarningMessage(message);
        result.setSuggestedProvider(suggestedProvider);
        result.setShouldSwitchProvider(suggestedProvider != null);
        return result;
    }
    
    /**
     * 创建未启用的结果
     */
    public static BudgetCheckResult disabled() {
        BudgetCheckResult result = new BudgetCheckResult();
        result.setStatus(Status.DISABLED);
        return result;
    }
    
    /**
     * 检查是否允许请求
     */
    public boolean isAllowed() {
        return status == Status.ALLOWED || status == Status.WARNING;
    }
    
    /**
     * 检查是否需要发出警告
     */
    public boolean isWarning() {
        return status == Status.WARNING;
    }
    
    /**
     * 检查是否超出预算
     */
    public boolean isExceeded() {
        return status == Status.EXCEEDED;
    }
    
    /**
     * 检查是否需要切换供应商
     */
    public boolean shouldSwitchProvider() {
        return shouldSwitchProvider != null && shouldSwitchProvider;
    }
    
    // Getter 和 Setter 方法
    public Status getStatus() {
        return status;
    }
    
    public void setStatus(Status status) {
        this.status = status;
    }
    
    public java.math.BigDecimal getCurrentDailyCost() {
        return currentDailyCost;
    }
    
    public void setCurrentDailyCost(java.math.BigDecimal currentDailyCost) {
        this.currentDailyCost = currentDailyCost;
    }
    
    public java.math.BigDecimal getCurrentMonthlyCost() {
        return currentMonthlyCost;
    }
    
    public void setCurrentMonthlyCost(java.math.BigDecimal currentMonthlyCost) {
        this.currentMonthlyCost = currentMonthlyCost;
    }
    
    public java.math.BigDecimal getDailyLimit() {
        return dailyLimit;
    }
    
    public void setDailyLimit(java.math.BigDecimal dailyLimit) {
        this.dailyLimit = dailyLimit;
    }
    
    public java.math.BigDecimal getMonthlyLimit() {
        return monthlyLimit;
    }
    
    public void setMonthlyLimit(java.math.BigDecimal monthlyLimit) {
        this.monthlyLimit = monthlyLimit;
    }
    
    public java.math.BigDecimal getEstimatedCost() {
        return estimatedCost;
    }
    
    public void setEstimatedCost(java.math.BigDecimal estimatedCost) {
        this.estimatedCost = estimatedCost;
    }
    
    public String getWarningMessage() {
        return warningMessage;
    }
    
    public void setWarningMessage(String warningMessage) {
        this.warningMessage = warningMessage;
    }
    
    public String getSuggestedProvider() {
        return suggestedProvider;
    }
    
    public void setSuggestedProvider(String suggestedProvider) {
        this.suggestedProvider = suggestedProvider;
    }
    
    public Boolean getShouldSwitchProvider() {
        return shouldSwitchProvider;
    }
    
    public void setShouldSwitchProvider(Boolean shouldSwitchProvider) {
        this.shouldSwitchProvider = shouldSwitchProvider;
    }
}
