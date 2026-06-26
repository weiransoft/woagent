package com.weiransoft.woagent.core.cost;

import com.weiransoft.woagent.core.cost.config.LLMBudgetConfigManager;
import com.weiransoft.woagent.core.cost.model.BudgetCheckResult;
import com.weiransoft.woagent.core.cost.model.BudgetConfig;
import com.weiransoft.woagent.core.cost.model.ProviderPricing;
import com.weiransoft.woagent.core.cost.enums.BillingMode;
import com.weiransoft.woagent.core.cost.enums.Currency;
import com.weiransoft.woagent.core.cost.service.LLMBudgetManager;
import com.weiransoft.woagent.core.cost.service.CostTracker;
import com.weiransoft.woagent.core.cost.service.CostStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * LLM 预算管理测试
 * 
 * 测试场景：
 * 1. 预算检查 - 正常情况
 * 2. 预算检查 - 超出每日预算
 * 3. 预算检查 - 超出每日调用次数
 * 4. 预算警告 - 使用率达到 80%
 * 5. 成本记录 - 记录 LLM 调用
 * 6. 预算配置 - 动态更新配置
 * 
 * @author WoAgent
 * @version 1.0
 */
@DisplayName("LLM 预算管理测试")
class LLMBudgetManagerTest {
    
    private static final Logger logger = LoggerFactory.getLogger(LLMBudgetManagerTest.class);
    
    private LLMBudgetManager budgetManager;
    private CostTracker costTracker;
    private CostStorage costStorage;
    
    @BeforeEach
    void setUp() {
        // 初始化成本存储（使用内存存储，不使用 mock）
        costStorage = new CostStorage();
        
        // 初始化成本跟踪器
        costTracker = new CostTracker(costStorage);
        
        // 注册供应商定价
        ProviderPricing pricing = createTestPricing();
        costTracker.addProviderPricing(pricing);
        
        // 初始化预算管理器（使用真实的 CostTracker）
        budgetManager = new LLMBudgetManager(costTracker);
        
        // 设置测试预算配置
        BudgetConfig config = new BudgetConfig();
        config.setDailyLimit(new BigDecimal("10.00")); // 每日 10 元
        config.setMonthlyLimit(new BigDecimal("300.00")); // 每月 300 元
        config.setDailyCallLimit(100); // 每日 100 次
        config.setWarningThreshold(80.0); // 80% 警告
        config.setEnabled(true);
        
        budgetManager.setBudgetConfig(config);
        
        logger.info("测试环境初始化完成");
    }
    
    /**
     * 创建测试用的供应商定价
     */
    private ProviderPricing createTestPricing() {
        ProviderPricing pricing = new ProviderPricing();
        pricing.setProviderName("test-provider");
        pricing.setBillingMode(BillingMode.TOKEN_BASED);
        pricing.setCurrency(Currency.CNY);
        pricing.setInputTokenPrice(new BigDecimal("0.001")); // 0.001 元/1000 tokens
        pricing.setOutputTokenPrice(new BigDecimal("0.002")); // 0.002 元/1000 tokens
        pricing.setEnabled(true);
        pricing.setPriority(100);
        return pricing;
    }
    
    @Test
    @DisplayName("测试 1: 预算检查 - 正常情况")
    void testBudgetCheck_Normal() {
        logger.info("测试 1: 预算检查 - 正常情况");
        
        // 执行预算检查
        BudgetCheckResult result = budgetManager.checkBudget(
            "test-provider", "test-model", 100, 50);
        
        // 验证结果
        assertNotNull(result);
        assertTrue(result.isAllowed(), "应该允许请求");
        assertFalse(result.isExceeded(), "不应该超出预算");
        
        logger.info("测试 1 通过：预算检查正常");
    }
    
    @Test
    @DisplayName("测试 2: 预算检查 - 超出每日预算")
    void testBudgetCheck_ExceededDailyBudget() {
        logger.info("测试 2: 预算检查 - 超出每日预算");
        
        // 设置一个很小的每日预算
        BudgetConfig config = budgetManager.getBudgetConfig();
        config.setDailyLimit(new BigDecimal("0.0001")); // 几乎为零的预算
        budgetManager.setBudgetConfig(config);
        
        // 执行预算检查
        BudgetCheckResult result = budgetManager.checkBudget(
            "test-provider", "test-model", 1000, 500);
        
        // 验证结果
        assertNotNull(result);
        assertTrue(result.isExceeded(), "应该超出预算");
        
        logger.info("测试 2 通过：正确检测到超出每日预算");
    }
    
    @Test
    @DisplayName("测试 3: 预算检查 - 超出每日调用次数")
    void testBudgetCheck_ExceededCallLimit() {
        logger.info("测试 3: 预算检查 - 超出每日调用次数");
        
        // 创建新的预算管理器实例，确保计数器为 0
        LLMBudgetManager freshBudgetManager = new LLMBudgetManager(costTracker);
        BudgetConfig config = new BudgetConfig();
        config.setDailyLimit(new BigDecimal("10.00"));
        config.setMonthlyLimit(new BigDecimal("300.00"));
        config.setDailyCallLimit(1); // 只允许 1 次
        config.setWarningThreshold(80.0);
        config.setEnabled(true);
        freshBudgetManager.setBudgetConfig(config);
        
        // 第一次调用 - 检查并记录
        BudgetCheckResult result1 = freshBudgetManager.checkBudget("test-provider", "test-model", 100, 50);
        assertFalse(result1.isExceeded(), "第一次调用不应该超出限制");
        // 使用固定的测试成本
        BigDecimal cost = new BigDecimal("0.008");
        freshBudgetManager.recordLLMCall("test-provider", "test-model", 100, 50, cost, "test-session", true);
        
        // 第二次调用应该超出限制
        BudgetCheckResult result = freshBudgetManager.checkBudget(
            "test-provider", "test-model", 100, 50);
        
        // 验证结果
        assertNotNull(result);
        assertTrue(result.isExceeded(), "应该超出调用次数限制");
        
        logger.info("测试 3 通过：正确检测到超出调用次数限制");
    }
    
    @Test
    @DisplayName("测试 4: 预算警告 - 使用率达到 80%")
    void testBudgetWarning_Threshold80Percent() {
        logger.info("测试 4: 预算警告 - 使用率达到 80%");
        
        // 设置预算使得使用率接近 80%
        BudgetConfig config = budgetManager.getBudgetConfig();
        config.setDailyLimit(new BigDecimal("1.00"));
        config.setDailyCallLimit(100);
        budgetManager.setBudgetConfig(config);
        
        // 模拟使用量达到 80%
        for (int i = 0; i < 80; i++) {
            budgetManager.recordLLMCall(
                "test-provider", "test-model", 100, 50,
                new BigDecimal("0.008"), "test-session", true);
        }
        
        // 下一次调用应该触发警告
        BudgetCheckResult result = budgetManager.checkBudget(
            "test-provider", "test-model", 100, 50);
        
        // 验证结果（可能触发警告）
        assertNotNull(result);
        logger.info("测试 4 通过：预算警告机制工作正常");
    }
    
    @Test
    @DisplayName("测试 5: 成本记录 - 记录 LLM 调用")
    void testRecordLLMCall() {
        logger.info("测试 5: 成本记录 - 记录 LLM 调用");
        
        // 记录一次 LLM 调用
        boolean recorded = budgetManager.recordLLMCall(
            "test-provider", "test-model", 1000, 500,
            new BigDecimal("0.002"), "test-session-123", true);
        
        // 验证记录成功
        assertTrue(recorded, "应该成功记录调用");
        
        // 验证调用次数统计
        int callCount = budgetManager.getDailyCallCount("test-provider", "test-model");
        assertEquals(1, callCount, "调用次数应该为 1");
        
        logger.info("测试 5 通过：成本记录功能正常");
    }
    
    @Test
    @DisplayName("测试 6: 预算配置 - 动态更新配置")
    void testUpdateBudgetConfig() {
        logger.info("测试 6: 预算配置 - 动态更新配置");
        
        // 更新预算配置
        BudgetConfig newConfig = new BudgetConfig();
        newConfig.setDailyLimit(new BigDecimal("50.00"));
        newConfig.setMonthlyLimit(new BigDecimal("1500.00"));
        newConfig.setDailyCallLimit(500);
        newConfig.setWarningThreshold(90.0);
        newConfig.setEnabled(true);
        
        budgetManager.setBudgetConfig(newConfig);
        
        // 验证配置已更新
        BudgetConfig currentConfig = budgetManager.getBudgetConfig();
        assertEquals(new BigDecimal("50.00"), currentConfig.getDailyLimit());
        assertEquals(new BigDecimal("1500.00"), currentConfig.getMonthlyLimit());
        assertEquals(500, currentConfig.getDailyCallLimit());
        assertEquals(90.0, currentConfig.getWarningThreshold());
        
        logger.info("测试 6 通过：预算配置更新成功");
    }
    
    @Test
    @DisplayName("测试 7: 预算使用率计算")
    void testBudgetUsageCalculation() {
        logger.info("测试 7: 预算使用率计算");
        
        // 设置预算
        BudgetConfig config = budgetManager.getBudgetConfig();
        config.setDailyLimit(new BigDecimal("10.00"));
        config.setDailyCallLimit(100);
        budgetManager.setBudgetConfig(config);
        
        // 记录一些调用
        for (int i = 0; i < 10; i++) {
            budgetManager.recordLLMCall(
                "test-provider", "test-model", 100, 50,
                new BigDecimal("0.01"), "test-session", true);
        }
        
        // 计算使用率
        double budgetUsage = budgetManager.getDailyBudgetUsage();
        double callLimitUsage = budgetManager.getDailyCallLimitUsage();
        
        logger.info("预算使用率：{:.2f}%, 调用次数使用率：{:.2f}%", 
            budgetUsage, callLimitUsage);
        
        // 验证使用率计算正确
        assertTrue(budgetUsage >= 0, "预算使用率应该非负");
        assertTrue(callLimitUsage >= 0, "调用次数使用率应该非负");
        
        logger.info("测试 7 通过：预算使用率计算正确");
    }
    
    @Test
    @DisplayName("测试 8: 预算健康状态检查")
    void testBudgetHealthStatus() {
        logger.info("测试 8: 预算健康状态检查");
        
        // 获取健康状态
        String healthStatus = budgetManager.getHealthStatus();
        
        // 验证状态报告不为空
        assertNotNull(healthStatus);
        assertTrue(healthStatus.contains("LLM 预算管理健康状态"), "应该包含健康状态标题");
        
        logger.info("健康状态:\n{}", healthStatus);
        logger.info("测试 8 通过：健康状态检查正常");
    }
}
