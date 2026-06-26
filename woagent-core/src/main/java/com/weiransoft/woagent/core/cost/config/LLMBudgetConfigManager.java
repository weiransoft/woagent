package com.weiransoft.woagent.core.cost.config;

import com.weiransoft.woagent.core.cost.model.BudgetConfig;
import com.weiransoft.woagent.core.cost.service.LLMBudgetManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.math.BigDecimal;

/**
 * LLM 预算配置管理
 * 
 * 功能：
 * 1. 从配置文件读取预算配置
 * 2. 支持动态更新预算配置
 * 3. 提供预算配置的访问接口
 * 
 * 配置项：
 * - woagent.budget.enabled: 是否启用预算管理
 * - woagent.budget.daily-limit: 每日预算限额（元）
 * - woagent.budget.monthly-limit: 每月预算限额（元）
 * - woagent.budget.daily-call-limit: 每日调用次数限制
 * - woagent.budget.warning-threshold: 警告阈值（百分比）
 * - woagent.budget.allow-override: 是否允许超出预算
 * 
 * @author WoAgent
 * @version 1.0
 */
@Component
@ConfigurationProperties(prefix = "woagent.budget")
public class LLMBudgetConfigManager {
    
    private static final Logger logger = LoggerFactory.getLogger(LLMBudgetConfigManager.class);
    
    /**
     * 是否启用预算管理
     */
    @Value("${woagent.budget.enabled:true}")
    private Boolean enabled;
    
    /**
     * 每日预算限额
     */
    @Value("${woagent.budget.daily-limit:100.00}")
    private BigDecimal dailyLimit;
    
    /**
     * 每月预算限额
     */
    @Value("${woagent.budget.monthly-limit:3000.00}")
    private BigDecimal monthlyLimit;
    
    /**
     * 每日调用次数限制
     */
    @Value("${woagent.budget.daily-call-limit:1000}")
    private Integer dailyCallLimit;
    
    /**
     * 警告阈值（百分比）
     */
    @Value("${woagent.budget.warning-threshold:80.0}")
    private Double warningThreshold;
    
    /**
     * 是否允许超出预算
     */
    @Value("${woagent.budget.allow-override:false}")
    private Boolean allowOverride;
    
    /**
     * 是否自动切换供应商
     */
    @Value("${woagent.budget.auto-switch-provider:true}")
    private Boolean autoSwitchProvider;
    
    /**
     * 预算管理器
     */
    private final LLMBudgetManager budgetManager;
    
    /**
     * 当前预算配置
     */
    private BudgetConfig currentConfig;
    
    /**
     * 构造函数
     */
    public LLMBudgetConfigManager(LLMBudgetManager budgetManager) {
        this.budgetManager = budgetManager;
        this.currentConfig = new BudgetConfig();
    }
    
    /**
     * 初始化配置
     */
    @PostConstruct
    public void init() {
        logger.info("初始化 LLM 预算配置...");
        
        // 应用配置
        applyConfig();
        
        logger.info("LLM 预算配置初始化完成");
    }
    
    /**
     * 应用配置到预算管理器
     */
    private void applyConfig() {
        currentConfig.setEnabled(enabled);
        currentConfig.setDailyLimit(dailyLimit);
        currentConfig.setMonthlyLimit(monthlyLimit);
        currentConfig.setDailyCallLimit(dailyCallLimit);
        currentConfig.setWarningThreshold(warningThreshold);
        currentConfig.setAllowOverride(allowOverride);
        currentConfig.setAutoSwitchProvider(autoSwitchProvider);
        
        // 更新到预算管理器
        budgetManager.setBudgetConfig(currentConfig);
        
        logger.info("预算配置已应用：enabled={}, dailyLimit={}, monthlyLimit={}, dailyCallLimit={}, warningThreshold={}",
            enabled, dailyLimit, monthlyLimit, dailyCallLimit, warningThreshold);
    }
    
    /**
     * 更新每日预算限额
     * 
     * @param newLimit 新的每日预算限额
     */
    public void updateDailyLimit(BigDecimal newLimit) {
        this.dailyLimit = newLimit;
        currentConfig.setDailyLimit(newLimit);
        budgetManager.setBudgetConfig(currentConfig);
        logger.info("更新每日预算限额：{}", newLimit);
    }
    
    /**
     * 更新每月预算限额
     * 
     * @param newLimit 新的每月预算限额
     */
    public void updateMonthlyLimit(BigDecimal newLimit) {
        this.monthlyLimit = newLimit;
        currentConfig.setMonthlyLimit(newLimit);
        budgetManager.setBudgetConfig(currentConfig);
        logger.info("更新每月预算限额：{}", newLimit);
    }
    
    /**
     * 更新每日调用次数限制
     * 
     * @param newLimit 新的每日调用次数限制
     */
    public void updateDailyCallLimit(Integer newLimit) {
        this.dailyCallLimit = newLimit;
        currentConfig.setDailyCallLimit(newLimit);
        budgetManager.setBudgetConfig(currentConfig);
        logger.info("更新每日调用次数限制：{}", newLimit);
    }
    
    /**
     * 更新警告阈值
     * 
     * @param newThreshold 新的警告阈值（百分比）
     */
    public void updateWarningThreshold(Double newThreshold) {
        this.warningThreshold = newThreshold;
        currentConfig.setWarningThreshold(newThreshold);
        budgetManager.setBudgetConfig(currentConfig);
        logger.info("更新警告阈值：{}%", newThreshold);
    }
    
    /**
     * 启用/禁用预算管理
     * 
     * @param enabled 是否启用
     */
    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
        currentConfig.setEnabled(enabled);
        budgetManager.setBudgetConfig(currentConfig);
        logger.info("预算管理已{}", enabled ? "启用" : "禁用");
    }
    
    /**
     * 获取当前预算配置
     * 
     * @return 预算配置
     */
    public BudgetConfig getCurrentConfig() {
        return currentConfig;
    }
    
    /**
     * 获取预算管理器
     * 
     * @return 预算管理器
     */
    public LLMBudgetManager getBudgetManager() {
        return budgetManager;
    }
    
    /**
     * 获取预算健康状态
     * 
     * @return 健康状态报告
     */
    public String getBudgetHealthStatus() {
        return budgetManager.getHealthStatus();
    }
    
    /**
     * 获取当日预算使用率
     * 
     * @return 使用率百分比
     */
    public double getDailyBudgetUsage() {
        return budgetManager.getDailyBudgetUsage();
    }
    
    /**
     * 获取当日调用次数使用率
     * 
     * @return 使用率百分比
     */
    public double getDailyCallLimitUsage() {
        return budgetManager.getDailyCallLimitUsage();
    }
}
