package com.weiransoft.woagent.business.cybernetics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * 策略池配置
 *
 * 参考 trae-multi-agent 的 StrategyResolver 和 CyberneticsIntegration 中的策略选择逻辑，
 * 提供三种预定义策略：保守/平衡/激进，并支持根据任务复杂度自动选择策略。
 *
 * 三种策略说明：
 * - 保守策略(conservative): 超时5分钟，最大重试3次，适用于高复杂度或高风险任务
 * - 平衡策略(balanced): 超时3分钟，最大重试2次，适用于中等复杂度任务
 * - 激进策略(aggressive): 超时1分钟，最大重试0次，适用于低复杂度或简单任务
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
@Component
@ConfigurationProperties(prefix = "woagent.cybernetics.strategy")
public class StrategyPoolConfig {

    private static final Logger logger = LoggerFactory.getLogger(StrategyPoolConfig.class);

    /** 保守策略：超时5分钟，最大重试3次 */
    private Strategy conservative = new Strategy(
            "conservative", 5, 3, "保守策略 - 适用于高复杂度或高风险任务，超时5分钟，最大重试3次"
    );

    /** 平衡策略：超时3分钟，最大重试2次 */
    private Strategy balanced = new Strategy(
            "balanced", 3, 2, "平衡策略 - 适用于中等复杂度任务，超时3分钟，最大重试2次"
    );

    /** 激进策略：超时1分钟，最大重试0次 */
    private Strategy aggressive = new Strategy(
            "aggressive", 1, 0, "激进策略 - 适用于低复杂度或简单任务，超时1分钟，无重试"
    );

    /**
     * 策略实体类
     */
    public static class Strategy {

        private String name;
        private int timeoutMinutes;
        private int maxRetries;
        private String description;

        public Strategy() {
        }

        public Strategy(String name, int timeoutMinutes, int maxRetries, String description) {
            this.name = name;
            this.timeoutMinutes = timeoutMinutes;
            this.maxRetries = maxRetries;
            this.description = description;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public int getTimeoutMinutes() {
            return timeoutMinutes;
        }

        public void setTimeoutMinutes(int timeoutMinutes) {
            this.timeoutMinutes = timeoutMinutes;
        }

        public int getMaxRetries() {
            return maxRetries;
        }

        public void setMaxRetries(int maxRetries) {
            this.maxRetries = maxRetries;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public long getTimeoutMs() {
            return timeoutMinutes * 60L * 1000L;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (o == null || getClass() != o.getClass()) return false;
            Strategy strategy = (Strategy) o;
            return timeoutMinutes == strategy.timeoutMinutes
                    && maxRetries == strategy.maxRetries
                    && Objects.equals(name, strategy.name);
        }

        @Override
        public int hashCode() {
            return Objects.hash(name, timeoutMinutes, maxRetries);
        }

        @Override
        public String toString() {
            return "Strategy{name='" + name + "', timeoutMinutes=" + timeoutMinutes
                    + ", maxRetries=" + maxRetries + ", description='" + description + "'}";
        }
    }

    /**
     * 根据任务复杂度选择策略
     *
     * @param complexity 任务复杂度（1-10）
     * @return 选择的策略
     */
    public Strategy selectStrategy(int complexity) {
        if (complexity > 7) {
            logger.debug("根据复杂度 {} 选择保守策略", complexity);
            return conservative;
        } else if (complexity >= 4) {
            logger.debug("根据复杂度 {} 选择平衡策略", complexity);
            return balanced;
        } else {
            logger.debug("根据复杂度 {} 选择激进策略", complexity);
            return aggressive;
        }
    }

    /**
     * 根据策略名称获取策略
     *
     * @param strategyName 策略名称
     * @return 对应的策略
     */
    public Strategy getStrategyByName(String strategyName) {
        if (strategyName == null || strategyName.isEmpty()) {
            return balanced;
        }
        switch (strategyName.toLowerCase()) {
            case "conservative": return conservative;
            case "balanced": return balanced;
            case "aggressive": return aggressive;
            default: return balanced;
        }
    }

    /**
     * 获取默认策略名称
     *
     * @return 默认策略名称
     */
    public String getDefaultStrategyName() {
        return balanced.getName();
    }

    /**
     * 根据复杂度推荐策略名称
     *
     * @param complexity 任务复杂度
     * @return 推荐的策略名称
     */
    public String recommendStrategy(int complexity) {
        return selectStrategy(complexity).getName();
    }

    public List<Strategy> getAllStrategies() {
        return Arrays.asList(conservative, balanced, aggressive);
    }

    public Strategy getConservative() { return conservative; }
    public void setConservative(Strategy conservative) { this.conservative = conservative; }
    public Strategy getBalanced() { return balanced; }
    public void setBalanced(Strategy balanced) { this.balanced = balanced; }
    public Strategy getAggressive() { return aggressive; }
    public void setAggressive(Strategy aggressive) { this.aggressive = aggressive; }

    /**
     * 验证策略池配置合法性
     *
     * @return 验证错误列表
     */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        validateStrategy(conservative, "保守策略", errors);
        validateStrategy(balanced, "平衡策略", errors);
        validateStrategy(aggressive, "激进策略", errors);
        return errors;
    }

    private void validateStrategy(Strategy strategy, String label, List<String> errors) {
        if (strategy == null) { errors.add(label + "不能为空"); return; }
        if (strategy.getName() == null || strategy.getName().isEmpty()) errors.add(label + "名称不能为空");
        if (strategy.getTimeoutMinutes() <= 0) errors.add(label + "超时时间必须大于0");
        if (strategy.getMaxRetries() < 0) errors.add(label + "最大重试次数不能为负数");
    }
}
