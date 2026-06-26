package com.weiransoft.woagent.core.cost.service;

import com.weiransoft.woagent.core.cost.model.BudgetCheckResult;
import com.weiransoft.woagent.core.cost.model.BudgetConfig;
import com.weiransoft.woagent.core.cost.model.CostRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * LLM 预算和配额管理器
 * 
 * 主要功能：
 * 1. 管理每日调用次数和成本预算
 * 2. 提供预算检查和配额控制
 * 3. 实现成本计算和记录
 * 4. 添加预算警告（使用率达到 80% 时警告）
 * 5. 支持多供应商和多模型的预算管理
 * 
 * @author WoAgent
 * @version 1.0
 */
@Component
public class LLMBudgetManager {
    
    private static final Logger logger = LoggerFactory.getLogger(LLMBudgetManager.class);
    
    /**
     * 预算配置
     */
    private BudgetConfig budgetConfig;
    
    /**
     * 成本跟踪器
     */
    private final CostTracker costTracker;
    
    /**
     * 每日调用次数计数器（按供应商和模型分组）
     * Key 格式：provider:model
     */
    private final Map<String, AtomicInteger> dailyCallCounts;
    
    /**
     * 每日调用次数计数器（按日期分组）
     * Key 格式：yyyy-MM-dd
     */
    private final Map<String, AtomicInteger> dailyCallsByDate;
    
    /**
     * 最后重置日期
     */
    private LocalDate lastResetDate;
    
    /**
     * 预算警告标志（避免重复警告）
     */
    private final Map<String, Boolean> warningFlags;
    
    /**
     * 默认构造函数
     */
    public LLMBudgetManager(CostTracker costTracker) {
        this.costTracker = costTracker;
        this.budgetConfig = new BudgetConfig();
        this.dailyCallCounts = new ConcurrentHashMap<>();
        this.dailyCallsByDate = new ConcurrentHashMap<>();
        this.warningFlags = new ConcurrentHashMap<>();
        this.lastResetDate = LocalDate.now();
        
        // 初始化默认预算配置
        initDefaultBudgetConfig();
    }
    
    /**
     * 初始化默认预算配置
     */
    private void initDefaultBudgetConfig() {
        budgetConfig.setDailyLimit(new BigDecimal("100.00")); // 每日预算 100 元
        budgetConfig.setMonthlyLimit(new BigDecimal("3000.00")); // 每月预算 3000 元
        budgetConfig.setDailyCallLimit(1000); // 每日调用 1000 次
        budgetConfig.setWarningThreshold(80.0); // 80% 警告阈值
        budgetConfig.setEnabled(true);
        budgetConfig.setAllowOverride(false);
        budgetConfig.setAutoSwitchProvider(true);
        logger.info("LLM 预算管理器初始化完成，默认配置：每日预算={}, 每月预算={}, 每日调用限制={}, 警告阈值={}%",
            budgetConfig.getDailyLimit(),
            budgetConfig.getMonthlyLimit(),
            budgetConfig.getDailyCallLimit(),
            budgetConfig.getWarningThreshold());
    }
    
    /**
     * 检查预算和配额
     * 
     * @param providerName 供应商名称
     * @param modelName 模型名称
     * @param inputTokens 输入 token 数量
     * @param outputTokens 输出 token 数量
     * @return 预算检查结果
     */
    public BudgetCheckResult checkBudget(String providerName, String modelName, 
                                         int inputTokens, int outputTokens) {
        // 如果未启用预算管理，直接允许
        if (!budgetConfig.getEnabled()) {
            logger.debug("预算管理未启用，直接允许请求");
            return BudgetCheckResult.disabled();
        }
        
        // 重置计数器（如果是新的一天）
        resetCountersIfNeeded();
        
        // 计算预估成本
        BigDecimal estimatedCost = calculateEstimatedCost(providerName, modelName, inputTokens, outputTokens);
        
        // 获取当前统计
        LocalDate today = LocalDate.now();
        String dateKey = today.toString();
        String modelKey = providerName + ":" + modelName;
        
        int currentDailyCalls = dailyCallsByDate.getOrDefault(dateKey, new AtomicInteger(0)).get();
        BigDecimal currentDailyCost = costTracker.getDailyCost(today);
        BigDecimal currentMonthlyCost = costTracker.getMonthlyCost(YearMonth.now().toString());
        
        // 创建预算检查结果
        BudgetCheckResult result = new BudgetCheckResult();
        result.setCurrentDailyCost(currentDailyCost);
        result.setCurrentMonthlyCost(currentMonthlyCost);
        result.setDailyLimit(budgetConfig.getDailyLimit());
        result.setMonthlyLimit(budgetConfig.getMonthlyLimit());
        result.setEstimatedCost(estimatedCost);
        
        // 1. 检查每日调用次数限制
        if (budgetConfig.isDailyCallLimitExceeded(currentDailyCalls)) {
            String message = String.format("超出每日调用次数限制：当前=%d, 限制=%d", 
                currentDailyCalls, budgetConfig.getDailyCallLimit());
            logger.warn(message);
            result.setStatus(BudgetCheckResult.Status.EXCEEDED);
            result.setWarningMessage(message);
            return result;
        }
        
        // 2. 检查每日预算
        if (budgetConfig.isDailyBudgetExceeded(currentDailyCost, estimatedCost)) {
            String message = String.format("超出每日预算：当前=%.2f, 预估=%.2f, 限额=%.2f",
                currentDailyCost, estimatedCost, budgetConfig.getDailyLimit());
            logger.warn(message);
            result.setStatus(BudgetCheckResult.Status.EXCEEDED);
            result.setWarningMessage(message);
            
            // 检查是否需要切换供应商
            if (budgetConfig.getAutoSwitchProvider()) {
                String fallbackProvider = budgetConfig.getNextFallbackProvider(providerName);
                result.setSuggestedProvider(fallbackProvider);
                result.setShouldSwitchProvider(fallbackProvider != null);
            }
            
            return result;
        }
        
        // 3. 检查每月预算
        if (budgetConfig.isMonthlyBudgetExceeded(currentMonthlyCost, estimatedCost)) {
            String message = String.format("超出每月预算：当前=%.2f, 预估=%.2f, 限额=%.2f",
                currentMonthlyCost, estimatedCost, budgetConfig.getMonthlyLimit());
            logger.warn(message);
            result.setStatus(BudgetCheckResult.Status.EXCEEDED);
            result.setWarningMessage(message);
            return result;
        }
        
        // 4. 检查警告阈值（不阻止请求，但发出警告）
        boolean needsWarning = false;
        StringBuilder warningMessage = new StringBuilder();
        
        // 检查每日调用次数警告
        if (budgetConfig.isNearDailyCallWarningThreshold(currentDailyCalls)) {
            needsWarning = true;
            warningMessage.append(String.format("【调用次数警告】当前=%d, 限制=%d, 使用率=%.1f%%",
                currentDailyCalls, budgetConfig.getDailyCallLimit(),
                (currentDailyCalls * 100.0 / budgetConfig.getDailyCallLimit())));
        }
        
        // 检查每日预算警告
        if (budgetConfig.isNearDailyWarningThreshold(currentDailyCost, estimatedCost)) {
            if (needsWarning) {
                warningMessage.append("; ");
            }
            needsWarning = true;
            BigDecimal newDailyCost = currentDailyCost.add(estimatedCost);
            warningMessage.append(String.format("【预算警告】当前=%.2f, 限额=%.2f, 使用率=%.1f%%",
                newDailyCost, budgetConfig.getDailyLimit(),
                (newDailyCost.multiply(new BigDecimal("100")).divide(budgetConfig.getDailyLimit(), 1, java.math.RoundingMode.HALF_UP))));
        }
        
        // 检查每月预算警告
        if (budgetConfig.isNearMonthlyWarningThreshold(currentMonthlyCost, estimatedCost)) {
            if (needsWarning) {
                warningMessage.append("; ");
            }
            needsWarning = true;
            BigDecimal newMonthlyCost = currentMonthlyCost.add(estimatedCost);
            warningMessage.append(String.format("【月度预算警告】当前=%.2f, 限额=%.2f, 使用率=%.1f%%",
                newMonthlyCost, budgetConfig.getMonthlyLimit(),
                (newMonthlyCost.multiply(new BigDecimal("100")).divide(budgetConfig.getMonthlyLimit(), 1, java.math.RoundingMode.HALF_UP))));
        }
        
        if (needsWarning) {
            // 避免重复警告（同一种警告只发送一次）
            String warningKey = dateKey + ":" + modelKey;
            if (!warningFlags.getOrDefault(warningKey, false)) {
                logger.warn("⚠️ BUDGET WARNING: {}", warningMessage);
                warningFlags.put(warningKey, true);
                result.setStatus(BudgetCheckResult.Status.WARNING);
                result.setWarningMessage(warningMessage.toString());
            } else {
                result.setStatus(BudgetCheckResult.Status.ALLOWED);
            }
        } else {
            result.setStatus(BudgetCheckResult.Status.ALLOWED);
        }
        
        return result;
    }
    
    /**
     * 记录 LLM 调用
     * 
     * @param providerName 供应商名称
     * @param modelName 模型名称
     * @param inputTokens 输入 token 数量
     * @param outputTokens 输出 token 数量
     * @param cost 实际成本
     * @param sessionId 会话 ID
     * @param success 是否成功
     * @return 是否记录成功
     */
    public boolean recordLLMCall(String providerName, String modelName,
                                 int inputTokens, int outputTokens,
                                 BigDecimal cost, String sessionId,
                                 boolean success) {
        try {
            // 重置计数器（如果是新的一天）
            resetCountersIfNeeded();
            
            // 更新调用次数统计
            LocalDate today = LocalDate.now();
            String dateKey = today.toString();
            String modelKey = providerName + ":" + modelName;
            
            dailyCallCounts.computeIfAbsent(modelKey, k -> new AtomicInteger(0)).incrementAndGet();
            dailyCallsByDate.computeIfAbsent(dateKey, k -> new AtomicInteger(0)).incrementAndGet();
            
            // 重置警告标志（新的一天）
            warningFlags.clear();
            
            // 创建成本记录
            CostRecord record = createCostRecord(providerName, modelName, 
                inputTokens, outputTokens, cost, sessionId, success);
            
            // 记录到成本跟踪器
            boolean recorded = costTracker.recordUsage(record);
            
            if (recorded && logger.isDebugEnabled()) {
                logger.debug("LLM 调用记录成功：provider={}, model={}, inputTokens={}, outputTokens={}, cost={}, success={}",
                    providerName, modelName, inputTokens, outputTokens, cost, success);
            }
            
            // 记录统计信息
            if (logger.isInfoEnabled()) {
                int totalCalls = dailyCallsByDate.get(dateKey).get();
                BigDecimal dailyCost = costTracker.getDailyCost(today);
                logger.info("LLM 调用统计 - 日期={}, 总调用次数={}, 当日成本={}", 
                    dateKey, totalCalls, dailyCost);
            }
            
            return recorded;
            
        } catch (Exception e) {
            logger.error("记录 LLM 调用失败：provider={}, model={}, error={}",
                providerName, modelName, e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 创建成本记录
     */
    private CostRecord createCostRecord(String providerName, String modelName,
                                        int inputTokens, int outputTokens,
                                        BigDecimal cost, String sessionId,
                                        boolean success) {
        CostRecord record = new CostRecord();
        record.setId(UUID.randomUUID().toString());
        record.setSessionId(sessionId);
        record.setProviderName(providerName);
        record.setModelName(modelName);
        record.setInputTokens(inputTokens);
        record.setOutputTokens(outputTokens);
        record.setTotalTokens(inputTokens + outputTokens);
        record.setTotalCost(cost);
        record.setSuccess(success);
        record.setRequestTime(LocalDateTime.now());
        record.setResponseTime(LocalDateTime.now());
        record.setCreatedAt(LocalDateTime.now());
        record.setUpdatedAt(LocalDateTime.now());
        
        // 计算输入和输出成本（简化处理，按 50% 分配）
        if (cost != null) {
            record.setInputCost(cost.multiply(new BigDecimal("0.5")));
            record.setOutputCost(cost.multiply(new BigDecimal("0.5")));
        }
        
        return record;
    }
    
    /**
     * 计算预估成本
     */
    private BigDecimal calculateEstimatedCost(String providerName, String modelName,
                                              int inputTokens, int outputTokens) {
        try {
            // 从 CostTracker 获取定价并计算
            var pricing = costTracker.getProviderPricing(providerName);
            if (pricing != null) {
                return pricing.calculateCost(modelName, inputTokens, outputTokens);
            }
            
            // 如果没有定价配置，返回零成本
            logger.warn("供应商定价配置缺失：provider={}, 使用零成本计算", providerName);
            return BigDecimal.ZERO;
            
        } catch (Exception e) {
            logger.error("计算预估成本失败：provider={}, model={}, error={}",
                providerName, modelName, e.getMessage(), e);
            return BigDecimal.ZERO;
        }
    }
    
    /**
     * 重置计数器（如果是新的一天）
     */
    private void resetCountersIfNeeded() {
        LocalDate today = LocalDate.now();
        if (!today.equals(lastResetDate)) {
            logger.info("重置每日计数器：旧日期={}, 新日期={}", lastResetDate, today);
            dailyCallCounts.clear();
            dailyCallsByDate.clear();
            warningFlags.clear();
            lastResetDate = today;
        }
    }
    
    /**
     * 获取每日调用次数统计
     * 
     * @param providerName 供应商名称
     * @param modelName 模型名称
     * @return 调用次数
     */
    public int getDailyCallCount(String providerName, String modelName) {
        resetCountersIfNeeded();
        String modelKey = providerName + ":" + modelName;
        return dailyCallCounts.getOrDefault(modelKey, new AtomicInteger(0)).get();
    }
    
    /**
     * 获取每日总调用次数
     * 
     * @return 总调用次数
     */
    public int getTotalDailyCallCount() {
        resetCountersIfNeeded();
        String dateKey = LocalDate.now().toString();
        return dailyCallsByDate.getOrDefault(dateKey, new AtomicInteger(0)).get();
    }
    
    /**
     * 获取预算配置
     */
    public BudgetConfig getBudgetConfig() {
        return budgetConfig;
    }
    
    /**
     * 设置预算配置
     */
    public void setBudgetConfig(BudgetConfig budgetConfig) {
        this.budgetConfig = budgetConfig;
        logger.info("更新预算配置：每日预算={}, 每月预算={}, 每日调用限制={}, 警告阈值={}%",
            budgetConfig.getDailyLimit(),
            budgetConfig.getMonthlyLimit(),
            budgetConfig.getDailyCallLimit(),
            budgetConfig.getWarningThreshold());
    }
    
    /**
     * 获取成本跟踪器
     */
    public CostTracker getCostTracker() {
        return costTracker;
    }
    
    /**
     * 获取当日预算使用率
     * 
     * @return 使用率百分比 (0-100)
     */
    public double getDailyBudgetUsage() {
        if (budgetConfig.getDailyLimit() == null || budgetConfig.getDailyLimit().compareTo(BigDecimal.ZERO) == 0) {
            return 0.0;
        }
        
        BigDecimal currentCost = costTracker.getDailyCost(LocalDate.now());
        return currentCost.multiply(new BigDecimal("100"))
            .divide(budgetConfig.getDailyLimit(), 2, java.math.RoundingMode.HALF_UP)
            .doubleValue();
    }
    
    /**
     * 获取当日调用次数使用率
     * 
     * @return 使用率百分比 (0-100)
     */
    public double getDailyCallLimitUsage() {
        if (budgetConfig.getDailyCallLimit() == null || budgetConfig.getDailyCallLimit() == 0) {
            return 0.0;
        }
        
        int currentCalls = getTotalDailyCallCount();
        return (currentCalls * 100.0) / budgetConfig.getDailyCallLimit();
    }
    
    /**
     * 检查预算管理器是否健康
     * 
     * @return 健康状态报告
     */
    public String getHealthStatus() {
        StringBuilder status = new StringBuilder();
        status.append("LLM 预算管理健康状态:\n");
        status.append(String.format("  启用状态：%b\n", budgetConfig.getEnabled()));
        status.append(String.format("  当日调用次数：%d / %d (%.1f%%)\n",
            getTotalDailyCallCount(),
            budgetConfig.getDailyCallLimit() != null ? budgetConfig.getDailyCallLimit() : 0,
            getDailyCallLimitUsage()));
        status.append(String.format("  当日成本：%.2f / %.2f (%.1f%%)\n",
            costTracker.getDailyCost(LocalDate.now()),
            budgetConfig.getDailyLimit() != null ? budgetConfig.getDailyLimit() : 0,
            getDailyBudgetUsage()));
        
        // 检查是否有警告
        if (getDailyBudgetUsage() >= 80.0 || getDailyCallLimitUsage() >= 80.0) {
            status.append("  ⚠️ 警告：使用率超过 80%");
        }
        
        return status.toString();
    }
}
