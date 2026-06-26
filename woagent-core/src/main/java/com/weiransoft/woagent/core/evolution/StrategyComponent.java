package com.weiransoft.woagent.core.evolution;

import java.util.UUID;

/**
 * 策略组件
 *
 * 封装Agent的问题解决策略定义，
 * 包括策略名称、算法描述、参数配置等。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
public class StrategyComponent implements AgentCodeComponent {

    private final String componentId;
    private String content;
    private String version;
    private String description;

    /**
     * 策略名称
     */
    private String strategyName;

    /**
     * 策略类型
     */
    private StrategyType strategyType;

    /**
     * 策略描述
     */
    private String strategyDescription;

    /**
     * 策略参数
     */
    private String parameters;

    /**
     * 策略类型枚举
     */
    public enum StrategyType {
        /**
         * 推导式策略
         */
        DEDUCTIVE("推导式", "从一般到特殊的推理过程"),
        /**
         * 归纳式策略
         */
        INDUCTIVE("归纳式", "从特殊到一般的推理过程"),
        /**
         * 递归式策略
         */
        RECURSIVE("递归式", "将问题分解为子问题解决"),
        /**
         * 分治式策略
         */
        DIVIDE_AND_CONQUER("分治式", "将问题分解为独立子问题"),
        /**
         * 回溯式策略
         */
        BACKTRACKING("回溯式", "尝试解决，不行则回退"),
        /**
         * 贪心式策略
         */
        GREEDY("贪心式", "每步选择局部最优解"),
        /**
         * 自适应策略
         */
        ADAPTIVE("自适应式", "根据情况动态调整策略");

        private final String displayName;
        private final String description;

        StrategyType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 构造函数
     */
    public StrategyComponent() {
        this.componentId = UUID.randomUUID().toString();
        this.version = "1.0.0";
    }

    /**
     * 构造函数
     *
     * @param strategyName 策略名称
     * @param strategyType 策略类型
     */
    public StrategyComponent(String strategyName, StrategyType strategyType) {
        this();
        this.strategyName = strategyName;
        this.strategyType = strategyType;
        this.content = strategyName + ": " + (strategyType != null ? strategyType.getDescription() : "");
    }

    @Override
    public String getComponentId() {
        return componentId;
    }

    @Override
    public ComponentType getComponentType() {
        return ComponentType.STRATEGY;
    }

    @Override
    public String getContent() {
        return content;
    }

    @Override
    public void setContent(String content) {
        this.content = content;
    }

    @Override
    public String getVersion() {
        return version;
    }

    @Override
    public String getDescription() {
        return description;
    }

    @Override
    public AgentCodeComponent deepCopy() {
        StrategyComponent copy = new StrategyComponent();
        copy.content = this.content;
        copy.version = incrementVersion(this.version);
        copy.description = this.description;
        copy.strategyName = this.strategyName;
        copy.strategyType = this.strategyType;
        copy.strategyDescription = this.strategyDescription;
        copy.parameters = this.parameters;
        return copy;
    }

    public String getStrategyName() {
        return strategyName;
    }

    public void setStrategyName(String strategyName) {
        this.strategyName = strategyName;
        updateContent();
    }

    public StrategyType getStrategyType() {
        return strategyType;
    }

    public void setStrategyType(StrategyType strategyType) {
        this.strategyType = strategyType;
        updateContent();
    }

    public String getStrategyDescription() {
        return strategyDescription;
    }

    public void setStrategyDescription(String strategyDescription) {
        this.strategyDescription = strategyDescription;
    }

    public String getParameters() {
        return parameters;
    }

    public void setParameters(String parameters) {
        this.parameters = parameters;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    private void updateContent() {
        this.content = strategyName + ": " + (strategyType != null ? strategyType.getDescription() : "");
    }

    private String incrementVersion(String version) {
        String[] parts = version.split("\\.");
        if (parts.length == 3) {
            int patch = Integer.parseInt(parts[2]) + 1;
            return parts[0] + "." + parts[1] + "." + patch;
        }
        return version + ".1";
    }
}
