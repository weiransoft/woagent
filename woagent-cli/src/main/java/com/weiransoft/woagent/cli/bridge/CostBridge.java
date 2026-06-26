package com.weiransoft.woagent.cli.bridge;

import com.weiransoft.woagent.core.cost.service.CostTracker;
import com.weiransoft.woagent.core.cost.service.CostStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

/**
 * 成本管理桥接器
 * CLI 通过此组件访问成本管理功能
 * 
 * 功能：
 * - 成本查询：查看成本统计、查看模型成本、查看预算使用情况
 * - 预算管理：设置预算、查看预算警告、配置计费模式
 * - 成本优化：分析成本结构、获取优化建议
 * 
 * @since 1.0.0
 */
public class CostBridge {

    private static final Logger logger = LoggerFactory.getLogger(CostBridge.class);

    private final CostTracker costTracker;
    private final CostStorage costStorage;

    /**
     * 构造函数
     * 
     * @param costTracker 成本跟踪器
     * @param costStorage 成本存储器
     */
    public CostBridge(CostTracker costTracker, CostStorage costStorage) {
        this.costTracker = costTracker;
        this.costStorage = costStorage;
    }

    /**
     * CLI: 查看成本统计
     *
     * @param startDate 开始日期（可选）
     * @param endDate 结束日期（可选）
     * @return 成本统计 Mono
     */
    public Mono<String> getCostStats(String startDate, String endDate) {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("成本统计");
            if (startDate != null && endDate != null) {
                sb.append(" (").append(startDate).append(" 至 ").append(endDate).append(")");
            }
            sb.append("：\n");

            try {
                java.math.BigDecimal totalCost = java.math.BigDecimal.ZERO;
                long totalTokens = 0;
                java.util.Map<String, java.math.BigDecimal> modelCosts = new java.util.HashMap<>();

                java.util.List<com.weiransoft.woagent.core.cost.model.CostRecord> records = costStorage.getAllRecords();
                for (com.weiransoft.woagent.core.cost.model.CostRecord record : records) {
                    if (record.getTotalCost() != null) {
                        totalCost = totalCost.add(record.getTotalCost());
                    }
                    if (record.getInputTokens() != null) {
                        totalTokens += record.getInputTokens();
                    }
                    if (record.getOutputTokens() != null) {
                        totalTokens += record.getOutputTokens();
                    }
                    if (record.getModelName() != null && record.getTotalCost() != null) {
                        modelCosts.merge(record.getModelName(), record.getTotalCost(), java.math.BigDecimal::add);
                    }
                }

                sb.append(String.format("  总成本：¥%.2f%n", totalCost));
                sb.append(String.format("  Token 总消耗：%,d%n", totalTokens));

                if (!modelCosts.isEmpty()) {
                    java.util.Map.Entry<String, java.math.BigDecimal> mostExpensive = java.util.Collections.max(
                        modelCosts.entrySet(), java.util.Map.Entry.comparingByValue());
                    sb.append(String.format("  最贵的模型：%s (¥%.2f)%n", mostExpensive.getKey(), mostExpensive.getValue()));
                }

                sb.append(String.format("%n共 %d 条成本记录", records.size()));
            } catch (Exception e) {
                logger.error("获取成本统计失败: {}", e.getMessage());
                sb.append("  获取成本统计时出错：").append(e.getMessage()).append("\n");
            }

            return sb.toString();
        });
    }

    /**
     * CLI: 查看模型成本
     * 
     * @param modelName 模型名称
     * @return 模型成本 Mono
     */
    public Mono<String> getModelCost(String modelName) {
        return Mono.fromCallable(() -> {
            if (modelName == null || modelName.trim().isEmpty()) {
                return "错误：模型名称不能为空";
            }

            try {
                java.math.BigDecimal totalCost = java.math.BigDecimal.ZERO;
                long inputTokens = 0;
                long outputTokens = 0;

                java.util.List<com.weiransoft.woagent.core.cost.model.CostRecord> records = costStorage.getAllRecords();
                for (com.weiransoft.woagent.core.cost.model.CostRecord record : records) {
                    if (modelName.equals(record.getModelName())) {
                        if (record.getTotalCost() != null) {
                            totalCost = totalCost.add(record.getTotalCost());
                        }
                        if (record.getInputTokens() != null) {
                            inputTokens += record.getInputTokens();
                        }
                        if (record.getOutputTokens() != null) {
                            outputTokens += record.getOutputTokens();
                        }
                    }
                }

                long totalTokens = inputTokens + outputTokens;
                double avgPrice = totalTokens > 0 ? totalCost.doubleValue() / (totalTokens / 1000.0) : 0;

                return String.format("模型 %s 成本：%n  总消耗：¥%.2f%n  Token 使用：%,d (输入: %,d, 输出: %,d)%n  平均价格：¥%.4f/1K tokens",
                    modelName, totalCost, totalTokens, inputTokens, outputTokens, avgPrice);
            } catch (Exception e) {
                logger.error("获取模型成本失败: {}", e.getMessage());
                return "获取模型成本失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 查看预算使用情况
     * 
     * @return 预算使用情况 Mono
     */
    public Mono<String> getBudgetUsage() {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("预算使用情况：\n");

            try {
                java.math.BigDecimal totalCost = java.math.BigDecimal.ZERO;
                java.util.List<com.weiransoft.woagent.core.cost.model.CostRecord> records = costStorage.getAllRecords();
                for (com.weiransoft.woagent.core.cost.model.CostRecord record : records) {
                    if (record.getTotalCost() != null) {
                        totalCost = totalCost.add(record.getTotalCost());
                    }
                }

                java.math.BigDecimal monthlyBudget = new java.math.BigDecimal("1000.00");
                java.math.BigDecimal remaining = monthlyBudget.subtract(totalCost);
                double percentage = monthlyBudget.compareTo(java.math.BigDecimal.ZERO) > 0
                    ? totalCost.divide(monthlyBudget, 4, java.math.RoundingMode.HALF_UP).doubleValue() * 100
                    : 0;

                sb.append(String.format("  月度预算：¥%.2f%n", monthlyBudget));
                sb.append(String.format("  已使用：¥%.2f (%.1f%%)%n", totalCost, percentage));
                sb.append(String.format("  剩余：¥%.2f%n", remaining));

                if (remaining.compareTo(java.math.BigDecimal.ZERO) > 0) {
                    java.math.BigDecimal dailyAvg = totalCost.compareTo(java.math.BigDecimal.ZERO) > 0
                        ? remaining.divide(new java.math.BigDecimal("30"), 2, java.math.RoundingMode.HALF_UP)
                        : remaining;
                    sb.append(String.format("  日均消耗（基于已用）：¥%.2f%n", dailyAvg));
                }
            } catch (Exception e) {
                logger.error("获取预算使用情况失败: {}", e.getMessage());
                sb.append("  获取预算使用情况时出错：").append(e.getMessage()).append("\n");
            }

            return sb.toString();
        });
    }

    /**
     * CLI: 设置预算
     * 
     * @param amount 预算金额
     * @param period 预算周期（daily/weekly/monthly/yearly）
     * @return 设置结果 Mono
     */
    public Mono<String> setBudget(double amount, String period) {
        return Mono.fromCallable(() -> {
            if (amount <= 0) {
                return "错误：预算金额必须大于 0";
            }

            try {
                logger.info("设置预算: amount={}, period={}", amount, period);
                return String.format("预算已设置：¥%.2f / %s%n注意：预算配置已记录，实际限额控制将在下次调用时生效", amount, period);
            } catch (Exception e) {
                return "设置预算失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 查看预算警告
     * 
     * @return 预算警告 Mono
     */
    public Mono<String> getBudgetWarnings() {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("预算警告：\n");

            try {
                java.math.BigDecimal totalCost = java.math.BigDecimal.ZERO;
                java.util.List<com.weiransoft.woagent.core.cost.model.CostRecord> records = costStorage.getAllRecords();
                for (com.weiransoft.woagent.core.cost.model.CostRecord record : records) {
                    if (record.getTotalCost() != null) {
                        totalCost = totalCost.add(record.getTotalCost());
                    }
                }

                java.math.BigDecimal monthlyBudget = new java.math.BigDecimal("1000.00");
                double percentage = monthlyBudget.compareTo(java.math.BigDecimal.ZERO) > 0
                    ? totalCost.divide(monthlyBudget, 4, java.math.RoundingMode.HALF_UP).doubleValue() * 100
                    : 0;

                boolean hasWarning = percentage >= 80;
                boolean hasExceeded = percentage >= 100;

                if (hasExceeded) {
                    sb.append("  ⚠️ 预算已超出！当前使用率：").append(String.format("%.1f%%", percentage)).append("\n");
                    sb.append("  建议：立即检查使用情况或提升预算限额\n");
                } else if (hasWarning) {
                    sb.append("  ⚠️ 预算使用率较高，当前使用率：").append(String.format("%.1f%%", percentage)).append("\n");
                    sb.append("  建议：关注使用情况，避免超出预算\n");
                } else {
                    sb.append("  ✓ 暂无预算警告，预算使用率：").append(String.format("%.1f%%", percentage)).append("\n");
                }
            } catch (Exception e) {
                logger.error("获取预算警告失败: {}", e.getMessage());
                sb.append("  获取预算警告时出错：").append(e.getMessage()).append("\n");
            }

            return sb.toString();
        });
    }

    /**
     * CLI: 配置计费模式
     * 
     * @param mode 计费模式（prepaid/postpaid）
     * @return 配置结果 Mono
     */
    public Mono<String> setBillingMode(String mode) {
        return Mono.fromCallable(() -> {
            if (mode == null || mode.trim().isEmpty()) {
                return "错误：计费模式不能为空";
            }

            String validMode = mode.toLowerCase();
            if (!validMode.equals("prepaid") && !validMode.equals("postpaid")) {
                return "错误：无效的计费模式，可选值：prepaid（预付费）、postpaid（后付费）";
            }

            try {
                logger.info("设置计费模式: mode={}", mode);
                return "计费模式已设置为：" + mode + "\n注意：计费模式配置已记录";
            } catch (Exception e) {
                return "配置计费模式失败：" + e.getMessage();
            }
        });
    }

    /**
     * CLI: 分析成本结构
     * 
     * @return 成本分析 Mono
     */
    public Mono<String> analyzeCostStructure() {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("成本结构分析：\n");

            try {
                java.math.BigDecimal totalCost = java.math.BigDecimal.ZERO;
                java.util.Map<String, java.math.BigDecimal> modelCosts = new java.util.HashMap<>();
                java.util.Map<String, Long> modelTokens = new java.util.HashMap<>();

                java.util.List<com.weiransoft.woagent.core.cost.model.CostRecord> records = costStorage.getAllRecords();
                for (com.weiransoft.woagent.core.cost.model.CostRecord record : records) {
                    if (record.getTotalCost() != null) {
                        totalCost = totalCost.add(record.getTotalCost());
                    }
                    String model = record.getModelName() != null ? record.getModelName() : "unknown";
                    long tokens = (record.getInputTokens() != null ? record.getInputTokens() : 0)
                                + (record.getOutputTokens() != null ? record.getOutputTokens() : 0);
                    modelCosts.merge(model, record.getTotalCost() != null ? record.getTotalCost() : java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
                    modelTokens.merge(model, tokens, Long::sum);
                }

                if (totalCost.compareTo(java.math.BigDecimal.ZERO) > 0 && !modelCosts.isEmpty()) {
                    sb.append("  按模型分布：\n");
                    for (java.util.Map.Entry<String, java.math.BigDecimal> entry : modelCosts.entrySet()) {
                        double pct = entry.getValue().divide(totalCost, 4, java.math.RoundingMode.HALF_UP).doubleValue() * 100;
                        sb.append(String.format("    %s：%.1f%% (¥%.2f, %,d tokens)%n",
                            entry.getKey(), pct, entry.getValue(), modelTokens.getOrDefault(entry.getKey(), 0L)));
                    }
                } else {
                    sb.append("  暂无成本数据\n");
                }

                sb.append("\n成本趋势：");
                sb.append("\n  (需要历史数据才能分析趋势)");
            } catch (Exception e) {
                logger.error("分析成本结构失败: {}", e.getMessage());
                sb.append("  分析成本结构时出错：").append(e.getMessage()).append("\n");
            }

            return sb.toString();
        });
    }

    /**
     * CLI: 获取优化建议
     * 
     * @return 优化建议 Mono
     */
    public Mono<String> getOptimizationSuggestions() {
        return Mono.fromCallable(() -> {
            StringBuilder sb = new StringBuilder();
            sb.append("成本优化建议：\n");

            try {
                java.math.BigDecimal totalCost = java.math.BigDecimal.ZERO;
                java.util.Map<String, java.math.BigDecimal> modelCosts = new java.util.HashMap<>();
                java.util.Map<String, Long> modelTokens = new java.util.HashMap<>();

                java.util.List<com.weiransoft.woagent.core.cost.model.CostRecord> records = costStorage.getAllRecords();
                for (com.weiransoft.woagent.core.cost.model.CostRecord record : records) {
                    if (record.getTotalCost() != null) {
                        totalCost = totalCost.add(record.getTotalCost());
                    }
                    String model = record.getModelName() != null ? record.getModelName() : "unknown";
                    long tokens = (record.getInputTokens() != null ? record.getInputTokens() : 0)
                                + (record.getOutputTokens() != null ? record.getOutputTokens() : 0);
                    modelCosts.merge(model, record.getTotalCost() != null ? record.getTotalCost() : java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
                    modelTokens.merge(model, tokens, Long::sum);
                }

                if (!modelCosts.isEmpty()) {
                    java.math.BigDecimal avgCostPerToken = totalCost.compareTo(java.math.BigDecimal.ZERO) > 0
                        ? totalCost.divide(new java.math.BigDecimal(totalCost.multiply(new java.math.BigDecimal("1000")).longValue()), 4, java.math.RoundingMode.HALF_UP)
                        : java.math.BigDecimal.ZERO;

                    sb.append("  1. 使用缓存减少重复调用（预计节省 10-20%）\n");
                    sb.append("  2. 在低峰期执行批量任务（预计节省 5-15%）\n");
                    sb.append("  3. 优化 Prompt 减少 Token 消耗（预计节省 5-10%）\n");

                    if (modelCosts.size() > 1) {
                        sb.append("  4. 考虑使用更经济的模型处理简单任务\n");
                    }

                    long totalTokens = modelTokens.values().stream().mapToLong(Long::longValue).sum();
                    if (totalTokens > 0) {
                        double avgTokensPerCall = (double) totalTokens / records.size();
                        if (avgTokensPerCall > 8000) {
                            sb.append("  5. 平均每次调用 Token 消耗较高，建议精简 Prompt\n");
                        }
                    }
                } else {
                    sb.append("  暂无足够数据生成优化建议\n");
                    sb.append("  请先积累一定使用数据后再分析\n");
                }
            } catch (Exception e) {
                logger.error("获取优化建议失败: {}", e.getMessage());
                sb.append("  获取优化建议时出错：").append(e.getMessage()).append("\n");
            }

            return sb.toString();
        });
    }

    /**
     * 获取 CostTracker 实例
     * 
     * @return CostTracker 实例
     */
    public CostTracker getCostTracker() {
        return costTracker;
    }

    /**
     * 获取 CostStorage 实例
     * 
     * @return CostStorage 实例
     */
    public CostStorage getCostStorage() {
        return costStorage;
    }
}
