package com.weiransoft.woagent.core.agent.loop;

/**
 * Agent Loop引擎类型枚举
 *
 * 定义了三种Agent Loop引擎模式：
 * - LEGACY: 传统模式，使用ReActEngine和ToolDrivenAssistant
 * - IMPLICIT: 隐式模式，使用新的ImplicitAgentLoop
 * - MIXED: 混合模式，新旧混合，逐步迁移
 *
 * @author woagent
 * @since 2026-04-11
 */
public enum AgentLoopType {

    /**
     * 传统模式
     * 使用现有ReActEngine和ToolDrivenAssistant
     * 依赖于字符串解析和正则表达式匹配
     */
    LEGACY("legacy", "传统Agent Loop引擎（ReAct+字符串解析）"),

    /**
     * 隐式模式
     * 使用新的ImplicitAgentLoop
     * 基于Spring AI原生ToolCall结构
     */
    IMPLICIT("implicit", "隐式状态Agent Loop引擎（Spring AI原生）"),

    /**
     * 混合模式
     * 新旧混合，逐步迁移
     * 通过灰度发布策略逐步切换
     */
    MIXED("mixed", "混合Agent Loop引擎（渐进式迁移）");

    private final String value;
    private final String description;

    AgentLoopType(String value, String description) {
        this.value = value;
        this.description = description;
    }

    /**
     * 获取配置值
     *
     * @return 配置值字符串
     */
    public String getValue() {
        return value;
    }

    /**
     * 获取描述
     *
     * @return 引擎类型描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 从配置值获取枚举
     *
     * @param value 配置值（如"legacy"、"implicit"、"mixed"）
     * @return 对应的AgentLoopType枚举，默认LEGACY
     */
    public static AgentLoopType fromValue(String value) {
        if (value == null) {
            return LEGACY;
        }

        for (AgentLoopType type : values()) {
            if (type.value.equalsIgnoreCase(value)) {
                return type;
            }
        }

        return LEGACY;
    }

    /**
     * 检查是否为传统模式
     *
     * @return 如果是LEGACY模式返回true
     */
    public boolean isLegacy() {
        return this == LEGACY;
    }

    /**
     * 检查是否为隐式模式
     *
     * @return 如果是IMPLICIT模式返回true
     */
    public boolean isImplicit() {
        return this == IMPLICIT;
    }

    /**
     * 检查是否为混合模式
     *
     * @return 如果是MIXED模式返回true
     */
    public boolean isMixed() {
        return this == MIXED;
    }

    @Override
    public String toString() {
        return String.format("AgentLoopType{value='%s', description='%s'}", value, description);
    }
}