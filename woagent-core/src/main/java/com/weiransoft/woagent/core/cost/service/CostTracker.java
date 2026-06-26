package com.weiransoft.woagent.core.cost.service;

import com.weiransoft.woagent.core.cache.CacheService;
import com.weiransoft.woagent.core.cost.model.*;
import com.weiransoft.woagent.core.cost.enums.Currency;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * 成本跟踪服务
 * 集成了缓存模块，提高性能
 * 
 * 功能特性：
 * - 多供应商成本跟踪和管理
 * - 预算检查和自动供应商切换
 * - 成本缓存和汇总统计
 * - 完整的错误处理和日志记录
 */
@Component
public class CostTracker {
    
    private static final Logger logger = LoggerFactory.getLogger(CostTracker.class);
    
    private final Map<String, ProviderPricing> providerPricingMap;
    private BudgetConfig budgetConfig;
    private final CostStorage costStorage;
    private final CacheService cacheService;
    private boolean enabled;
    private Currency defaultCurrency;
    private String currentProvider;
    private final Map<LocalDate, BigDecimal> dailyCostCache;
    private final Map<String, BigDecimal> monthlyCostCache;
    private final Map<String, BigDecimal> sessionCostCache;
    private CostMetricsService costMetricsService;
    
    /**
     * 构造函数（兼容旧版本）
     */
    public CostTracker(CostStorage costStorage) {
        this(costStorage, null);
    }
    
    /**
     * 构造函数
     */
    public CostTracker(CostStorage costStorage, CacheService cacheService) {
        this.providerPricingMap = new ConcurrentHashMap<>();
        this.budgetConfig = new BudgetConfig();
        this.costStorage = costStorage;
        this.cacheService = cacheService;
        this.enabled = true;
        this.defaultCurrency = Currency.USD;
        this.currentProvider = null;
        this.dailyCostCache = new ConcurrentHashMap<>();
        this.monthlyCostCache = new ConcurrentHashMap<>();
        this.sessionCostCache = new ConcurrentHashMap<>();
    }
    
    /**
     * 设置成本监控服务
     */
    public void setCostMetricsService(CostMetricsService costMetricsService) {
        this.costMetricsService = costMetricsService;
    }
    
    /**
     * 获取成本监控服务
     */
    public CostMetricsService getCostMetricsService() {
        return costMetricsService;
    }
    
    /**
     * 检查预算
     */
    public BudgetCheckResult checkBudget(String providerName, String modelName, int inputTokens, int outputTokens) {
        // 尝试从缓存获取预算检查结果
        String cacheKey = "budget:" + providerName + ":" + modelName + ":" + inputTokens + ":" + outputTokens;
        if (cacheService != null) {
            try {
                Object cachedResult = cacheService.get("cost", cacheKey);
                if (cachedResult != null) {
                    return (BudgetCheckResult) cachedResult;
                }
            } catch (Exception e) {
                // 缓存获取失败，继续执行
            }
        }
        
        // 计算预估成本
        BigDecimal estimatedCost = calculateEstimatedCost(providerName, modelName, inputTokens, outputTokens);
        
        // 检查每日预算
        LocalDate today = LocalDate.now();
        BigDecimal dailyCost = getDailyCost(today);
        BigDecimal newDailyCost = dailyCost.add(estimatedCost);
        
        // 检查每月预算
        String monthKey = YearMonth.now().toString();
        BigDecimal monthlyCost = getMonthlyCost(monthKey);
        BigDecimal newMonthlyCost = monthlyCost.add(estimatedCost);
        
        // 创建预算检查结果
        BudgetCheckResult result;
        
        // 检查是否超出预算
        boolean isDailyExceeded = budgetConfig.isDailyBudgetExceeded(dailyCost, estimatedCost);
        boolean isMonthlyExceeded = budgetConfig.isMonthlyBudgetExceeded(monthlyCost, estimatedCost);
        boolean isExceeded = isDailyExceeded || isMonthlyExceeded;
        
        // 检查是否接近警告阈值
        boolean isDailyWarning = budgetConfig.isNearDailyWarningThreshold(dailyCost, estimatedCost);
        boolean isMonthlyWarning = budgetConfig.isNearMonthlyWarningThreshold(monthlyCost, estimatedCost);
        boolean isWarning = (isDailyWarning || isMonthlyWarning) && !isExceeded;
        
        if (isExceeded) {
            String warningMessage = "Budget exceeded: daily=" + newDailyCost + ", monthly=" + newMonthlyCost;
            String suggestedProvider = budgetConfig.getNextFallbackProvider(providerName);
            result = BudgetCheckResult.exceeded(warningMessage, suggestedProvider);
            
            // 更新预算超出指标
            if (costMetricsService != null) {
                costMetricsService.incrementBudgetExceededCount();
            }
        } else if (isWarning) {
            String warningMessage = "Budget warning: daily=" + newDailyCost + ", monthly=" + newMonthlyCost;
            result = BudgetCheckResult.warning(warningMessage);
            
            // 更新预算警告指标
            if (costMetricsService != null) {
                costMetricsService.incrementBudgetWarningCount();
            }
        } else {
            result = BudgetCheckResult.allowed();
        }
        
        // 缓存预算检查结果（5分钟）
        if (cacheService != null) {
            try {
                cacheService.put("cost", cacheKey, result);
            } catch (Exception e) {
                // 缓存设置失败，继续执行
            }
        }
        
        return result;
    }
    
    /**
     * 记录使用情况
     * 
     * @param record 成本记录
     * @return 是否记录成功
     */
    public boolean recordUsage(CostRecord record) {
        if (record == null) {
            logger.warn("尝试记录空的使用情况");
            return false;
        }

        try {
            if (logger.isDebugEnabled()) {
                logger.debug("记录使用情况: provider={}, model={}, inputTokens={}, outputTokens={}", 
                    record.getProviderName(), record.getModelName(), 
                    record.getInputTokens(), record.getOutputTokens());
            }
            
            boolean success = costStorage.addRecord(record);
            
            if (success) {
                updateCostCache(record);
                clearRelatedCache(record);
                
                if (costMetricsService != null) {
                    costMetricsService.incrementCostRecordCount();
                    // 延迟更新指标，避免高频调用时的性能问题
                    if (System.currentTimeMillis() % 10 == 0) {
                        costMetricsService.updateCostMetrics();
                    }
                }
                
                if (logger.isInfoEnabled()) {
                    logger.info("使用情况记录成功: provider={}, model={}, cost={}", 
                        record.getProviderName(), record.getModelName(), record.getTotalCost());
                }
            } else {
                logger.error("使用情况记录失败: costStorage.addRecord 返回 false");
            }
            
            return success;
        } catch (Exception e) {
            logger.error("记录使用情况失败: provider={}, model={}, error={}", 
                record.getProviderName(), record.getModelName(), e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 获取每日成本
     */
    public BigDecimal getDailyCost(LocalDate date) {
        // 尝试从内存缓存获取
        BigDecimal cachedCost = dailyCostCache.get(date);
        if (cachedCost != null) {
            return cachedCost;
        }
        
        // 尝试从分布式缓存获取
        if (cacheService != null) {
            try {
                String cacheKey = "daily_cost:" + date.toString();
                BigDecimal distributedCost = (BigDecimal) cacheService.get("cost", cacheKey);
                if (distributedCost != null) {
                    dailyCostCache.put(date, distributedCost);
                    return distributedCost;
                }
            } catch (Exception e) {
                // 缓存获取失败，继续执行
            }
        }
        
        // 从存储计算
        BigDecimal cost = calculateDailyCost(date);
        
        // 更新缓存
        dailyCostCache.put(date, cost);
        if (cacheService != null) {
            try {
                String cacheKey = "daily_cost:" + date.toString();
                cacheService.put("cost", cacheKey, cost);
            } catch (Exception e) {
                // 缓存设置失败，继续执行
            }
        }
        
        return cost;
    }
    
    /**
     * 获取每月成本
     */
    public BigDecimal getMonthlyCost(String monthKey) {
        // 尝试从内存缓存获取
        BigDecimal cachedCost = monthlyCostCache.get(monthKey);
        if (cachedCost != null) {
            return cachedCost;
        }
        
        // 尝试从分布式缓存获取
        if (cacheService != null) {
            try {
                String cacheKey = "monthly_cost:" + monthKey;
                BigDecimal distributedCost = (BigDecimal) cacheService.get("cost", cacheKey);
                if (distributedCost != null) {
                    monthlyCostCache.put(monthKey, distributedCost);
                    return distributedCost;
                }
            } catch (Exception e) {
                // 缓存获取失败，继续执行
            }
        }
        
        // 从存储计算
        BigDecimal cost = calculateMonthlyCost(monthKey);
        
        // 更新缓存
        monthlyCostCache.put(monthKey, cost);
        if (cacheService != null) {
            try {
                String cacheKey = "monthly_cost:" + monthKey;
                cacheService.put("cost", cacheKey, cost);
            } catch (Exception e) {
                // 缓存设置失败，继续执行
            }
        }
        
        return cost;
    }
    
    /**
     * 获取会话成本
     */
    public BigDecimal getSessionCost(String sessionId) {
        // 尝试从内存缓存获取
        BigDecimal cachedCost = sessionCostCache.get(sessionId);
        if (cachedCost != null) {
            return cachedCost;
        }
        
        // 尝试从分布式缓存获取
        if (cacheService != null) {
            try {
                String cacheKey = "session_cost:" + sessionId;
                BigDecimal distributedCost = (BigDecimal) cacheService.get("cost", cacheKey);
                if (distributedCost != null) {
                    sessionCostCache.put(sessionId, distributedCost);
                    return distributedCost;
                }
            } catch (Exception e) {
                // 缓存获取失败，继续执行
            }
        }
        
        // 从存储计算
        BigDecimal cost = calculateSessionCost(sessionId);
        
        // 更新缓存
        sessionCostCache.put(sessionId, cost);
        if (cacheService != null) {
            try {
                String cacheKey = "session_cost:" + sessionId;
                cacheService.put("cost", cacheKey, cost);
            } catch (Exception e) {
                // 缓存设置失败，继续执行
            }
        }
        
        return cost;
    }
    
    /**
     * 更新成本缓存
     */
    private void updateCostCache(CostRecord record) {
        if (record.getTotalCost() == null) {
            return;
        }
        
        // 更新每日成本缓存
        if (record.getCreatedAt() != null) {
            LocalDate date = record.getCreatedAt().toLocalDate();
            dailyCostCache.compute(date, (key, oldValue) -> {
                if (oldValue == null) {
                    return record.getTotalCost();
                }
                return oldValue.add(record.getTotalCost());
            });
            
            // 更新分布式缓存
            if (cacheService != null) {
                try {
                    String dailyCacheKey = "daily_cost:" + date.toString();
                    cacheService.evict("cost", dailyCacheKey);
                } catch (Exception e) {
                    // 缓存清除失败，继续执行
                }
            }
        }
        
        // 更新每月成本缓存
        if (record.getCreatedAt() != null) {
            YearMonth yearMonth = YearMonth.from(record.getCreatedAt());
            String monthKey = yearMonth.toString();
            monthlyCostCache.compute(monthKey, (key, oldValue) -> {
                if (oldValue == null) {
                    return record.getTotalCost();
                }
                return oldValue.add(record.getTotalCost());
            });
            
            // 更新分布式缓存
            if (cacheService != null) {
                try {
                    String monthlyCacheKey = "monthly_cost:" + monthKey;
                    cacheService.evict("cost", monthlyCacheKey);
                } catch (Exception e) {
                    // 缓存清除失败，继续执行
                }
            }
        }
        
        // 更新会话成本缓存
        if (record.getSessionId() != null) {
            sessionCostCache.compute(record.getSessionId(), (key, oldValue) -> {
                if (oldValue == null) {
                    return record.getTotalCost();
                }
                return oldValue.add(record.getTotalCost());
            });
            
            // 更新分布式缓存
            if (cacheService != null) {
                try {
                    String sessionCacheKey = "session_cost:" + record.getSessionId();
                    cacheService.evict("cost", sessionCacheKey);
                } catch (Exception e) {
                    // 缓存清除失败，继续执行
                }
            }
        }
    }
    
    /**
     * 清除相关缓存
     * 
     * 实现精细化的缓存失效策略，只清除与当前记录相关的缓存项
     * 避免清除整个 cost 缓存区域，提高缓存命中率
     * 
     * @param record 成本记录
     */
    private void clearRelatedCache(CostRecord record) {
        if (cacheService == null) {
            return;
        }

        try {
            if (logger.isDebugEnabled()) {
                logger.debug("清除相关缓存: provider={}, model={}", 
                    record.getProviderName(), record.getModelName());
            }
            
            // 批量缓存操作，减少缓存服务调用次数
            List<String> cacheKeysToEvict = new ArrayList<>();
            
            // 清除预算检查相关缓存（只清除特定供应商和模型的缓存）
            if (record.getProviderName() != null && record.getModelName() != null) {
                String budgetCacheKeyPrefix = "budget:" + record.getProviderName() + ":" + record.getModelName();
                cacheKeysToEvict.add(budgetCacheKeyPrefix);
            }
            
            // 清除成本汇总缓存
            cacheKeysToEvict.add("cost_summary");
            
            // 清除当日的成本汇总缓存
            if (record.getCreatedAt() != null) {
                LocalDate date = record.getCreatedAt().toLocalDate();
                String todayCacheKey = "cost_summary:" + date.toString();
                cacheKeysToEvict.add(todayCacheKey);
            }
            
            // 清除每日成本缓存
            if (record.getCreatedAt() != null) {
                LocalDate date = record.getCreatedAt().toLocalDate();
                String dailyCacheKey = "daily_cost:" + date.toString();
                cacheKeysToEvict.add(dailyCacheKey);
                
                // 清除每月成本缓存
                YearMonth yearMonth = YearMonth.from(record.getCreatedAt());
                String monthKey = yearMonth.toString();
                String monthlyCacheKey = "monthly_cost:" + monthKey;
                cacheKeysToEvict.add(monthlyCacheKey);
            }
            
            // 清除会话成本缓存
            if (record.getSessionId() != null) {
                String sessionCacheKey = "session_cost:" + record.getSessionId();
                cacheKeysToEvict.add(sessionCacheKey);
            }
            
            // 批量执行缓存清除
            for (String key : cacheKeysToEvict) {
                cacheService.evict("cost", key);
            }
            
            if (logger.isDebugEnabled()) {
                logger.debug("相关缓存清除完成，清除了 {} 个缓存项", cacheKeysToEvict.size());
            }
        } catch (Exception e) {
            logger.error("清除相关缓存失败: error={}", e.getMessage(), e);
        }
        
        // 清除内存缓存
        if (record.getCreatedAt() != null) {
            LocalDate date = record.getCreatedAt().toLocalDate();
            dailyCostCache.remove(date);
            
            YearMonth yearMonth = YearMonth.from(record.getCreatedAt());
            String monthKey = yearMonth.toString();
            monthlyCostCache.remove(monthKey);
        }
        
        if (record.getSessionId() != null) {
            sessionCostCache.remove(record.getSessionId());
        }
    }
    
    /**
     * 计算预估成本
     * 
     * @param providerName 供应商名称
     * @param modelName 模型名称
     * @param inputTokens 输入 token 数量
     * @param outputTokens 输出 token 数量
     * @return 预估成本
     */
    private BigDecimal calculateEstimatedCost(String providerName, String modelName, int inputTokens, int outputTokens) {
        ProviderPricing pricing = providerPricingMap.get(providerName);
        if (pricing == null) {
            logger.warn("供应商定价配置缺失: provider={}, 使用零成本计算", providerName);
            return BigDecimal.ZERO;
        }
        
        BigDecimal cost = pricing.calculateCost(modelName, inputTokens, outputTokens);
        logger.debug("计算预估成本: provider={}, model={}, inputTokens={}, outputTokens={}, cost={}", 
            providerName, modelName, inputTokens, outputTokens, cost);
        
        return cost;
    }
    
    /**
     * 计算每日成本
     * 
     * @param date 日期
     * @return 每日成本
     */
    private BigDecimal calculateDailyCost(LocalDate date) {
        try {
            logger.debug("计算每日成本: date={}", date);
            List<CostRecord> records = costStorage.getRecordsByDate(date);
            BigDecimal cost = records.stream()
                .map(CostRecord::getTotalCost)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            logger.info("每日成本计算完成: date={}, cost={}, recordCount={}", date, cost, records.size());
            return cost;
        } catch (Exception e) {
            logger.error("计算每日成本失败: date={}, error={}", date, e.getMessage(), e);
            return BigDecimal.ZERO;
        }
    }
    
    /**
     * 计算每月成本
     * 
     * @param monthKey 月份键（格式：YYYY-MM）
     * @return 每月成本
     */
    private BigDecimal calculateMonthlyCost(String monthKey) {
        try {
            logger.debug("计算每月成本: monthKey={}", monthKey);
            YearMonth yearMonth = YearMonth.parse(monthKey);
            LocalDate startDate = yearMonth.atDay(1);
            LocalDate endDate = yearMonth.atEndOfMonth();
            
            List<CostRecord> records = costStorage.getRecordsByDateRange(startDate, endDate);
            BigDecimal cost = records.stream()
                .map(CostRecord::getTotalCost)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            logger.info("每月成本计算完成: monthKey={}, cost={}, recordCount={}", monthKey, cost, records.size());
            return cost;
        } catch (Exception e) {
            logger.error("计算每月成本失败: monthKey={}, error={}", monthKey, e.getMessage(), e);
            return BigDecimal.ZERO;
        }
    }
    
    /**
     * 计算会话成本
     * 
     * @param sessionId 会话 ID
     * @return 会话成本
     */
    private BigDecimal calculateSessionCost(String sessionId) {
        try {
            logger.debug("计算会话成本: sessionId={}", sessionId);
            List<CostRecord> records = costStorage.getRecordsBySession(sessionId);
            BigDecimal cost = records.stream()
                .map(CostRecord::getTotalCost)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
            
            logger.info("会话成本计算完成: sessionId={}, cost={}, recordCount={}", sessionId, cost, records.size());
            return cost;
        } catch (Exception e) {
            logger.error("计算会话成本失败: sessionId={}, error={}", sessionId, e.getMessage(), e);
            return BigDecimal.ZERO;
        }
    }
    
    /**
     * 获取回退供应商
     */
    private String getFallbackProvider(String currentProvider) {
        List<String> fallbackProviders = budgetConfig.getFallbackProviders();
        for (String provider : fallbackProviders) {
            if (!provider.equals(currentProvider) && providerPricingMap.containsKey(provider)) {
                return provider;
            }
        }
        return null;
    }
    
    /**
     * 获取成本汇总
     */
    public CostSummary getSummary() {
        // 尝试从缓存获取
        String cacheKey = "cost_summary:" + LocalDate.now().toString();
        if (cacheService != null) {
            try {
                CostSummary cachedSummary = (CostSummary) cacheService.get("cost", cacheKey);
                if (cachedSummary != null) {
                    return cachedSummary;
                }
            } catch (Exception e) {
                // 缓存获取失败，继续执行
            }
        }
        
        // 计算汇总
        CostSummary summary = new CostSummary();
        summary.setGeneratedAt(LocalDateTime.now());
        summary.setCurrency(defaultCurrency);
        
        // 设置每日成本
        LocalDate today = LocalDate.now();
        BigDecimal dailyCost = getDailyCost(today);
        summary.setDailyCost(dailyCost);
        summary.setDailyLimit(budgetConfig.getDailyLimit());
        
        // 设置每月成本
        String currentMonth = YearMonth.now().toString();
        BigDecimal monthlyCost = getMonthlyCost(currentMonth);
        summary.setMonthlyCost(monthlyCost);
        summary.setMonthlyLimit(budgetConfig.getMonthlyLimit());
        
        // 计算模型使用统计
        List<ModelStats> modelStatsList = new ArrayList<>();
        Map<String, ModelStats> modelStatsMap = new HashMap<>();
        
        // 从存储获取所有记录
        try {
            List<CostRecord> allRecords = costStorage.getAllRecords();
            
            // 计算总使用量
            int totalInputTokens = 0;
            int totalOutputTokens = 0;
            int totalRequests = 0;
            
            for (CostRecord record : allRecords) {
                totalRequests++;
                if (record.getInputTokens() != null) {
                    totalInputTokens += record.getInputTokens();
                }
                if (record.getOutputTokens() != null) {
                    totalOutputTokens += record.getOutputTokens();
                }
                
                // 计算模型统计
                if (record.getProviderName() != null && record.getModelName() != null) {
                    String modelKey = record.getProviderName() + ":" + record.getModelName();
                    ModelStats stats = modelStatsMap.getOrDefault(modelKey, new ModelStats());
                    
                    // 更新模型统计
                    stats.setModelName(record.getModelName());
                    stats.setRequestCount(stats.getRequestCount() + 1);
                    
                    if (record.getInputTokens() != null) {
                        stats.setInputTokens(stats.getInputTokens() + record.getInputTokens());
                    }
                    if (record.getOutputTokens() != null) {
                        stats.setOutputTokens(stats.getOutputTokens() + record.getOutputTokens());
                    }
                    if (record.getTotalCost() != null) {
                        stats.setTotalCost(stats.getTotalCost().add(record.getTotalCost()));
                    }
                    
                    // 计算总 token 数量
                    stats.calculateTotalTokens();
                    stats.calculateAverageTokensPerRequest();
                    stats.calculateAverageCostPerRequest();
                    
                    modelStatsMap.put(modelKey, stats);
                }
            }
            
            // 设置总使用量
            summary.setTotalInputTokens(totalInputTokens);
            summary.setTotalOutputTokens(totalOutputTokens);
            summary.setTotalTokens(totalInputTokens + totalOutputTokens);
            summary.setTotalRequests(totalRequests);
            
            // 转换为列表
            modelStatsList.addAll(modelStatsMap.values());
        } catch (Exception e) {
            // 忽略错误
        }
        
        summary.setModelStats(modelStatsList);
        
        // 缓存汇总结果（10分钟）
        if (cacheService != null) {
            try {
                cacheService.put("cost", cacheKey, summary);
            } catch (Exception e) {
                // 缓存设置失败，继续执行
            }
        }
        
        return summary;
    }
    
    /**
     * 获取供应商定价
     */
    public ProviderPricing getProviderPricing(String providerName) {
        return providerPricingMap.get(providerName);
    }
    
    /**
     * 添加供应商定价
     */
    public void addProviderPricing(ProviderPricing pricing) {
        if (pricing != null) {
            providerPricingMap.put(pricing.getProviderName(), pricing);
        }
    }
    
    /**
     * 注册供应商定价
     * 与 addProviderPricing 方法功能相同，为了兼容 CostModuleConfig 中的调用
     */
    public void registerProviderPricing(ProviderPricing pricing) {
        addProviderPricing(pricing);
    }
    
    /**
     * 设置预算配置
     */
    public void setBudgetConfig(BudgetConfig budgetConfig) {
        this.budgetConfig = budgetConfig;
    }
    
    /**
     * 获取预算配置
     */
    public BudgetConfig getBudgetConfig() {
        return budgetConfig;
    }
    
    /**
     * 设置启用状态
     */
    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }
    
    /**
     * 获取启用状态
     */
    public boolean isEnabled() {
        return enabled;
    }
    
    /**
     * 设置默认货币
     */
    public void setDefaultCurrency(Currency defaultCurrency) {
        this.defaultCurrency = defaultCurrency;
    }
    
    /**
     * 获取默认货币
     */
    public Currency getDefaultCurrency() {
        return defaultCurrency;
    }
    
    /**
     * 设置当前供应商
     */
    public void setCurrentProvider(String currentProvider) {
        this.currentProvider = currentProvider;
    }
    
    /**
     * 获取当前供应商
     */
    public String getCurrentProvider() {
        return currentProvider;
    }
}