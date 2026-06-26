package com.weiransoft.woagent.core.cost.service;

import com.weiransoft.woagent.core.cost.model.CostSummary;
import com.weiransoft.woagent.core.observability.MetricsService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 成本监控服务
 * 集成到监控模块，提供成本相关的指标
 */
@Component
public class CostMetricsService {

    private final MetricsService metricsService;
    private final CostTracker costTracker;
    private final MeterRegistry meterRegistry;

    // 成本指标引用
    private final AtomicReference<BigDecimal> todayCost = new AtomicReference<>(BigDecimal.ZERO);
    private final AtomicReference<BigDecimal> thisMonthCost = new AtomicReference<>(BigDecimal.ZERO);
    private final AtomicReference<BigDecimal> totalCost = new AtomicReference<>(BigDecimal.ZERO);

    /**
     * 构造函数
     * 使用 @Lazy 注解延迟注入 CostTracker，避免循环依赖
     */
    public CostMetricsService(MetricsService metricsService, @Lazy CostTracker costTracker, MeterRegistry meterRegistry) {
        this.metricsService = metricsService;
        this.costTracker = costTracker;
        this.meterRegistry = meterRegistry;

        // 注册成本相关指标
        registerCostMetrics();
    }

    /**
     * 注册成本指标
     */
    private void registerCostMetrics() {
        // 今日成本指标
        Gauge.builder("WoAgent.cost.today", todayCost, ref -> ref.get().doubleValue())
                .description("Today's cost")
                .register(meterRegistry);

        // 本月成本指标
        Gauge.builder("WoAgent.cost.this_month", thisMonthCost, ref -> ref.get().doubleValue())
                .description("This month's cost")
                .register(meterRegistry);

        // 总成本指标
        Gauge.builder("WoAgent.cost.total", totalCost, ref -> ref.get().doubleValue())
                .description("Total cost")
                .register(meterRegistry);

        // 成本记录计数器
        Counter.builder("WoAgent.cost.records")
                .description("Number of cost records")
                .register(meterRegistry);

        // 预算警告计数器
        Counter.builder("WoAgent.cost.budget.warnings")
                .description("Number of budget warnings")
                .register(meterRegistry);

        // 预算超出计数器
        Counter.builder("WoAgent.cost.budget.exceeded")
                .description("Number of budget exceeded events")
                .register(meterRegistry);
    }

    /**
     * 更新成本指标
     */
    public void updateCostMetrics() {
        // 更新今日成本
        BigDecimal today = costTracker.getDailyCost(LocalDate.now());
        todayCost.set(today);

        // 更新本月成本
        String currentMonth = YearMonth.now().toString();
        BigDecimal monthCost = costTracker.getMonthlyCost(currentMonth);
        thisMonthCost.set(monthCost);

        // 更新总成本（从存储计算所有记录的成本总和）
        try {
            // 获取成本汇总，其中包含总成本信息
            CostSummary summary = costTracker.getSummary();
            // 计算总成本
            BigDecimal total = BigDecimal.ZERO;
            for (com.weiransoft.woagent.core.cost.model.ModelStats stats : summary.getModelStats()) {
                total = total.add(stats.getTotalCost());
            }
            totalCost.set(total);
        } catch (Exception e) {
            // 如果获取汇总失败，使用本月成本作为 fallback
            totalCost.set(monthCost);
        }
    }

    /**
     * 增加成本记录计数
     */
    public void incrementCostRecordCount() {
        Counter counter = Counter.builder("WoAgent.cost.records")
                .description("Number of cost records")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 增加预算警告计数
     */
    public void incrementBudgetWarningCount() {
        Counter counter = Counter.builder("WoAgent.cost.budget.warnings")
                .description("Number of budget warnings")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 增加预算超出计数
     */
    public void incrementBudgetExceededCount() {
        Counter counter = Counter.builder("WoAgent.cost.budget.exceeded")
                .description("Number of budget exceeded events")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 获取今日成本
     */
    public BigDecimal getTodayCost() {
        return todayCost.get();
    }

    /**
     * 获取本月成本
     */
    public BigDecimal getThisMonthCost() {
        return thisMonthCost.get();
    }

    /**
     * 获取总成本
     */
    public BigDecimal getTotalCost() {
        return totalCost.get();
    }
}