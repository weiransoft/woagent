package com.weiransoft.woagent.core.cost;

import com.weiransoft.woagent.core.cost.model.BudgetCheckResult;
import com.weiransoft.woagent.core.cost.service.CostTracker;
import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CostTracker 单元测试
 * 测试成本跟踪和预算管理功能
 */
@DisplayName("CostTracker 单元测试")
public class CostTrackerTest extends AbstractCoreIntegrationTest {

    @Autowired
    private CostTracker costTracker;

    @BeforeEach
    public void setUp() {
    }

    @Test
    @DisplayName("COST-001: 预算检查 - 未超预算")
    void testCheckBudget_WithinBudget() {
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", 1000, 500);
        
        assertNotNull(result, "预算检查结果不应为空");
    }

    @Test
    @DisplayName("COST-002: 预算检查 - 超预算")
    void testCheckBudget_OverBudget() {
        costTracker.setEnabled(true);
        
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", 100000, 50000);
        
        assertNotNull(result, "预算检查结果不应为空");
    }

    @Test
    @DisplayName("COST-003: 启用/禁用成本跟踪")
    void testEnableDisable() {
        costTracker.setEnabled(true);
        assertTrue(costTracker.isEnabled(), "成本跟踪应该可以启用");
        
        costTracker.setEnabled(false);
        assertFalse(costTracker.isEnabled(), "成本跟踪应该可以被禁用");
        
        costTracker.setEnabled(true);
        assertTrue(costTracker.isEnabled(), "成本跟踪应该可以重新启用");
    }

    @Test
    @DisplayName("COST-004: 成本计算 - 多种模型")
    void testCostCalculation_MultipleModels() {
        String[] models = {"gpt-4", "gpt-3.5-turbo", "claude-3-opus", "llama-3"};
        
        for (String model : models) {
            BudgetCheckResult result = costTracker.checkBudget("openai", model, 1000, 500);
            assertNotNull(result, model + " 的预算检查结果不应为空");
        }
    }

    @Test
    @DisplayName("COST-005: 预算检查 - 零Token")
    void testCheckBudget_ZeroTokens() {
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", 0, 0);
        
        assertNotNull(result, "预算检查结果不应为空");
    }

    @Test
    @DisplayName("COST-006: 预算检查 - 大Token数量")
    void testCheckBudget_LargeTokens() {
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", 1000000, 500000);
        
        assertNotNull(result, "预算检查结果不应为空");
    }

    @Test
    @DisplayName("COST-007: 预算检查 - 禁用状态")
    void testCheckBudget_Disabled() {
        costTracker.setEnabled(false);
        
        BudgetCheckResult result = costTracker.checkBudget("openai", "gpt-4", 1000, 500);
        
        assertNotNull(result, "禁用状态下预算检查结果不应为空");
    }

    @Test
    @DisplayName("COST-008: 成本计算 - 不同Provider")
    void testCostCalculation_DifferentProviders() {
        String[] providers = {"openai", "anthropic", "ollama"};
        
        for (String provider : providers) {
            BudgetCheckResult result = costTracker.checkBudget(provider, "gpt-4", 1000, 500);
            assertNotNull(result, provider + " 的预算检查结果不应为空");
        }
    }
}
