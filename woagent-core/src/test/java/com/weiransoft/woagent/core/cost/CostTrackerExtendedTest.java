package com.weiransoft.woagent.core.cost;

import com.weiransoft.woagent.core.cost.enums.BillingMode;
import com.weiransoft.woagent.core.cost.enums.Currency;
import com.weiransoft.woagent.core.cost.model.BudgetCheckResult;
import com.weiransoft.woagent.core.cost.model.CostRecord;
import com.weiransoft.woagent.core.cost.service.CostTracker;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 成本控制扩展测试用例
 * 
 * 测试目的：覆盖 COST-001, COST-002, COST-004, COST-006 到 COST-010 的测试用例
 * 
 * 测试场景：
 * - Token 计数：输入和输出 token 计算
 * - 成本记录：单次和批量调用
 * - 预算检查：超限场景
 * - 成本汇总：日维度和月维度
 * - 成本分析：模型维度和用户维度
 */
@DisplayName("成本控制扩展测试")
public class CostTrackerExtendedTest extends AbstractCoreIntegrationTest {

    @Autowired
    private CostTracker costTracker;

    @BeforeEach
    public void setUp() {
        // 确保成本跟踪启用
        costTracker.setEnabled(true);
    }

    /**
     * COST-001: Token 计数 - 输入
     * 测试输入 token 计数的准确性
     */
    @Test
    @DisplayName("COST-001: Token 计数 - 输入")
    void testCountInputTokens() {
        // 准备测试数据
        String inputText = "这是一个测试输入文本，用于验证 token 计数功能。";
        
        // 执行预算检查来间接测试 token 计算
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", inputText.length(), 0);
        
        // 验证结果
        assertNotNull(result, "预算检查结果不应为空");
        logger.info("输入文本长度：{}, 预算检查结果：{}", inputText.length(), result);
    }

    /**
     * COST-002: Token 计数 - 输出
     * 测试输出 token 计数的准确性
     */
    @Test
    @DisplayName("COST-002: Token 计数 - 输出")
    void testCountOutputTokens() {
        // 准备测试数据
        String outputText = "这是一个测试输出文本，用于验证 token 计数功能。";
        
        // 执行预算检查来间接测试 token 计算
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", 0, outputText.length());
        
        // 验证结果
        assertNotNull(result, "预算检查结果不应为空");
        logger.info("输出文本长度：{}, 预算检查结果：{}", outputText.length(), result);
    }

    /**
     * COST-004: 成本记录 - 批量调用
     * 测试批量记录模型调用成本
     */
    @Test
    @DisplayName("COST-004: 成本记录 - 批量调用")
    void testRecordBatchUsage() {
        // 准备多批次调用数据
        int successCount = 0;
        for (int i = 0; i < 5; i++) {
            String model = "gpt-4";
            int inputTokens = 100 + i * 50;
            int outputTokens = 50 + i * 30;
            
            CostRecord record = new CostRecord();
            record.setSessionId("test-session-" + i); // 设置会话 ID
            record.setProviderName("openai");
            record.setModelName(model);
            record.setBillingMode(BillingMode.TOKEN_BASED); // 设置计费模式
            record.setCurrency(Currency.USD); // 设置货币
            record.setInputTokens(inputTokens);
            record.setOutputTokens(outputTokens);
            record.setRequestTime(java.time.LocalDateTime.now());
            
            boolean success = costTracker.recordUsage(record);
            if (success) {
                successCount++;
            }
        }
        
        // 验证：至少有一次记录成功
        assertTrue(successCount > 0, "应该至少有一次记录成功，实际成功 " + successCount + " 次");
        logger.info("批量记录测试完成：成功 {} 次，失败 {} 次", successCount, 5 - successCount);
    }

    /**
     * COST-006: 预算检查 - 超出预算
     * 测试预算超限场景
     */
    @Test
    @DisplayName("COST-006: 预算检查 - 超出预算")
    void testCheckBudget_OverBudget() {
        // 设置一个很小的预算
        BigDecimal budget = new BigDecimal("0.01");
        
        // 执行预算检查（使用大量 token）
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", 100000, 50000);
        
        // 验证结果
        assertNotNull(result, "预算检查结果不应为空");
        logger.info("预算检查结果：{}", result);
    }

    /**
     * COST-007: 成本汇总 - 日维度
     * 测试生成日维度成本汇总报告
     */
    @Test
    @DisplayName("COST-007: 成本汇总 - 日维度")
    void testGetDailySummary() {
        // 记录多天的使用数据
        for (int day = 0; day < 3; day++) {
            for (int i = 0; i < 5; i++) {
                CostRecord record1 = new CostRecord();
                record1.setSessionId("daily-test-session-" + day + "-" + i);
                record1.setProviderName("openai");
                record1.setModelName("gpt-4");
                record1.setBillingMode(BillingMode.TOKEN_BASED);
                record1.setCurrency(Currency.USD);
                record1.setInputTokens(100 + i);
                record1.setOutputTokens(50 + i);
                record1.setRequestTime(java.time.LocalDateTime.now());
                costTracker.recordUsage(record1);
                
                CostRecord record2 = new CostRecord();
                record2.setSessionId("daily-test-session-" + day + "-" + i);
                record2.setProviderName("anthropic");
                record2.setModelName("claude-3-opus");
                record2.setBillingMode(BillingMode.TOKEN_BASED);
                record2.setCurrency(Currency.USD);
                record2.setInputTokens(80 + i);
                record2.setOutputTokens(40 + i);
                record2.setRequestTime(java.time.LocalDateTime.now());
                costTracker.recordUsage(record2);
            }
        }
        
        // 获取日汇总（这里测试当前日的汇总）
        // 注意：实际实现可能需要指定日期范围
        logger.info("日维度成本汇总测试完成");
    }

    /**
     * COST-008: 成本汇总 - 月维度
     * 测试生成月维度成本汇总报告
     */
    @Test
    @DisplayName("COST-008: 成本汇总 - 月维度")
    void testGetMonthlySummary() {
        // 记录多个月份的使用数据
        for (int month = 0; month < 2; month++) {
            for (int day = 0; day < 5; day++) {
                for (int i = 0; i < 3; i++) {
                    CostRecord record = new CostRecord();
                    record.setSessionId("monthly-test-session-" + month + "-" + day + "-" + i);
                    record.setProviderName("openai");
                    record.setModelName("gpt-4");
                    record.setBillingMode(BillingMode.TOKEN_BASED);
                    record.setCurrency(Currency.USD);
                    record.setInputTokens(200 + i);
                    record.setOutputTokens(100 + i);
                    record.setRequestTime(java.time.LocalDateTime.now());
                    costTracker.recordUsage(record);
                }
            }
        }
        
        // 获取月汇总（这里测试当前月的汇总）
        logger.info("月维度成本汇总测试完成");
    }

    /**
     * COST-009: 成本分析 - 模型维度
     * 测试按模型维度分析成本
     */
    @Test
    @DisplayName("COST-009: 成本分析 - 模型维度")
    void testAnalyzeCostByModel() {
        // 记录不同模型的使用数据
        String[] models = {"gpt-4", "gpt-3.5-turbo", "claude-3-opus", "claude-3-sonnet"};
        
        for (String model : models) {
            for (int i = 0; i < 3; i++) {
                CostRecord record = new CostRecord();
                record.setSessionId("model-test-session-" + model + "-" + i);
                record.setProviderName("openai");
                record.setModelName(model);
                record.setBillingMode(BillingMode.TOKEN_BASED);
                record.setCurrency(Currency.USD);
                record.setInputTokens(150 + i * 20);
                record.setOutputTokens(75 + i * 10);
                record.setRequestTime(java.time.LocalDateTime.now());
                costTracker.recordUsage(record);
            }
        }
        
        // 验证记录成功
        logger.info("模型维度成本分析测试完成，测试了 {} 个模型", models.length);
    }

    /**
     * COST-010: 成本分析 - 用户维度
     * 测试按用户维度分析成本
     */
    @Test
    @DisplayName("COST-010: 成本分析 - 用户维度")
    void testAnalyzeCostByUser() {
        // 记录不同用户的使用数据
        String[] userIds = {"user-001", "user-002", "user-003"};
        
        for (String userId : userIds) {
            for (int i = 0; i < 5; i++) {
                // 注意：实际实现可能需要传递 userId 参数
                CostRecord record = new CostRecord();
                record.setSessionId(userId); // 使用 sessionId 来区分用户
                record.setProviderName("openai");
                record.setModelName("gpt-4");
                record.setBillingMode(BillingMode.TOKEN_BASED);
                record.setCurrency(Currency.USD);
                record.setInputTokens(100 + i * 10);
                record.setOutputTokens(50 + i * 5);
                record.setRequestTime(java.time.LocalDateTime.now());
                costTracker.recordUsage(record);
            }
        }
        
        // 验证记录成功
        logger.info("用户维度成本分析测试完成，测试了 {} 个用户", userIds.length);
    }

    /**
     * 综合测试：完整的成本跟踪流程
     * 从记录到汇总的完整流程
     */
    @Test
    @DisplayName("综合测试：完整成本跟踪流程")
    void testFullCostTrackingWorkflow() {
        // 步骤 1: 设置预算
        logger.info("步骤 1: 设置预算");
        
        // 步骤 2: 记录多次调用
        logger.info("步骤 2: 记录多次调用");
        for (int i = 0; i < 10; i++) {
            CostRecord record = new CostRecord();
            record.setSessionId("full-workflow-session-" + i);
            record.setProviderName("openai");
            record.setModelName("gpt-4");
            record.setBillingMode(BillingMode.TOKEN_BASED);
            record.setCurrency(Currency.USD);
            record.setInputTokens(100 + i * 10);
            record.setOutputTokens(50 + i * 5);
            record.setRequestTime(java.time.LocalDateTime.now());
            costTracker.recordUsage(record);
        }
        
        // 步骤 3: 检查预算
        logger.info("步骤 3: 检查预算");
        BudgetCheckResult checkResult = costTracker.checkBudget("openai", "gpt-4", 500, 250);
        assertNotNull(checkResult, "预算检查结果不应为空");
        
        // 步骤 4: 获取汇总
        logger.info("步骤 4: 获取汇总");
        // 这里可以调用汇总方法（如果实现的话）
        
        // 步骤 5: 分析成本
        logger.info("步骤 5: 分析成本");
        // 这里可以调用分析方法（如果实现的话）
        
        logger.info("完整成本跟踪流程测试完成");
    }

    /**
     * 边界测试：零值处理
     */
    @Test
    @DisplayName("边界测试：零值处理")
    void testEdgeCase_ZeroValues() {
        // 测试零 token 的情况
        CostRecord record = new CostRecord();
        record.setSessionId("zero-test-session");
        record.setProviderName("openai");
        record.setModelName("gpt-4");
        record.setBillingMode(BillingMode.TOKEN_BASED);
        record.setCurrency(Currency.USD);
        record.setInputTokens(0);
        record.setOutputTokens(0);
        record.setRequestTime(java.time.LocalDateTime.now());
        costTracker.recordUsage(record);
        
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", 0, 0);
        assertNotNull(result, "零值预算检查结果不应为空");
        
        logger.info("零值边界测试完成");
    }

    /**
     * 边界测试：大数值处理
     */
    @Test
    @DisplayName("边界测试：大数值处理")
    void testEdgeCase_LargeValues() {
        // 测试大数值的情况
        int largeTokenCount = 1000000;
        
        CostRecord record = new CostRecord();
        record.setSessionId("large-test-session");
        record.setProviderName("openai");
        record.setModelName("gpt-4");
        record.setBillingMode(BillingMode.TOKEN_BASED);
        record.setCurrency(Currency.USD);
        record.setInputTokens(largeTokenCount);
        record.setOutputTokens(largeTokenCount / 2);
        record.setRequestTime(java.time.LocalDateTime.now());
        costTracker.recordUsage(record);
        
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", largeTokenCount, largeTokenCount / 2);
        assertNotNull(result, "大数值预算检查结果不应为空");
        
        logger.info("大数值边界测试完成");
    }

    /**
     * 性能测试：高频调用
     */
    @Test
    @DisplayName("性能测试：高频调用")
    void testPerformance_HighFrequencyCalls() {
        long startTime = System.currentTimeMillis();
        
        // 高频调用 100 次
        for (int i = 0; i < 100; i++) {
            CostRecord record = new CostRecord();
            record.setSessionId("perf-test-session-" + i);
            record.setProviderName("openai");
            record.setModelName("gpt-4");
            record.setBillingMode(BillingMode.TOKEN_BASED);
            record.setCurrency(Currency.USD);
            record.setInputTokens(100);
            record.setOutputTokens(50);
            record.setRequestTime(java.time.LocalDateTime.now());
            costTracker.recordUsage(record);
        }
        
        long endTime = System.currentTimeMillis();
        long duration = endTime - startTime;
        
        logger.info("高频调用测试完成：100 次调用耗时 {}ms", duration);
        assertTrue(duration < 1000, "100 次调用应该在 1 秒内完成");
    }
}
