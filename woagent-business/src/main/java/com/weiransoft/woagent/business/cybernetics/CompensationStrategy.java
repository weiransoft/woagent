package com.weiransoft.woagent.business.cybernetics;

import java.util.List;

/**
 * 补偿策略枚举
 *
 * 参考 trae-multi-agent 的 GuardCoordinator 补偿策略库实现，
 * 支持前馈/反馈/混合三种补偿类型。
 *
 * 补偿策略用于在检测到错误或风险时，提供预定义的恢复动作。
 * 三种补偿类型的区别：
 * - feedforward（前馈补偿）: 在错误发生前基于预测采取预防性措施
 * - feedback（反馈补偿）: 在错误发生后基于实际结果采取纠正性措施
 * - hybrid（混合补偿）: 结合前馈和反馈两种方式，提供更全面的补偿
 *
 * 枚举值分为两类：
 * 1. 通用补偿策略（用于 FeedbackControlService 的补偿机制）：
 *    - MORE_CHECKPOINTS: 增加检查点频率
 *    - CONSERVATIVE_FALLBACK: 降级为保守策略
 *    - HUMAN_APPROVAL: 需要人工审批
 *    - RETRY: 自动重试执行
 *    - ROLLBACK: 回滚到上一检查点
 *
 * 2. 错误类型补偿策略（用于 GuardService 的补偿策略库）：
 *    - TIMEOUT: 超时错误 → 前馈策略
 *    - MEMORY_ERROR: 内存错误 → 反馈策略
 *    - SYNTAX_ERROR: 语法错误 → 前馈策略
 *    - NETWORK_ERROR: 网络错误 → 混合策略
 *    - UNKNOWN: 未知错误 → 反馈策略
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public enum CompensationStrategy {

    /**
     * 增加检查点策略 - 在关键步骤增加验证检查点
     * 适用于中等风险场景，通过增加验证频率来降低遗漏风险
     */
    MORE_CHECKPOINTS("more_checkpoints", "general", "hybrid",
            List.of("增加检查点频率", "缩短心跳间隔", "增加验证步骤"),
            2, 0.8),

    /**
     * 保守回退策略 - 降级为保守执行策略
     * 适用于高风险场景，回退到安全状态
     */
    CONSERVATIVE_FALLBACK("conservative_fallback", "general", "feedback",
            List.of("降级为保守策略", "减少并发度", "增加超时时间"),
            1, 0.9),

    /**
     * 人工审批策略 - 需要人工介入审批
     * 适用于严重风险场景，暂停执行等待人工确认
     */
    HUMAN_APPROVAL("human_approval", "general", "feedback",
            List.of("暂停执行", "通知人工审批", "等待确认后继续"),
            1, 0.95),

    /**
     * 重试策略 - 自动重试执行
     * 适用于可恢复的临时性错误
     */
    RETRY("retry", "general", "feedforward",
            List.of("自动重试执行", "增加重试间隔", "限制重试次数"),
            3, 0.7),

    /**
     * 回滚策略 - 回滚到上一检查点
     * 适用于执行结果严重偏离预期的情况
     */
    ROLLBACK("rollback", "general", "feedback",
            List.of("回滚到上一检查点", "恢复上下文状态", "重新执行"),
            2, 0.85),

    /**
     * 超时错误补偿策略 - 前馈策略
     * 在执行前增加超时时间、简化任务、启用缓存
     */
    TIMEOUT("strat_timeout", "timeout", "feedforward",
            List.of("增加超时时间", "简化任务", "启用缓存"),
            3, 0.8),

    /**
     * 内存错误补偿策略 - 反馈策略
     * 在错误发生后减少并发、清理内存、优化数据结构
     */
    MEMORY_ERROR("strat_memory", "memory_error", "feedback",
            List.of("减少并发", "清理内存", "优化数据结构"),
            4, 0.75),

    /**
     * 语法错误补偿策略 - 前馈策略
     * 在执行前进行语法检查、格式化代码、使用lint工具
     */
    SYNTAX_ERROR("strat_syntax", "syntax_error", "feedforward",
            List.of("语法检查", "格式化代码", "使用lint工具"),
            2, 0.9),

    /**
     * 网络错误补偿策略 - 混合策略
     * 结合前馈和反馈：重试连接、使用备用节点、降级服务
     */
    NETWORK_ERROR("strat_network", "network_error", "hybrid",
            List.of("重试连接", "使用备用节点", "降级服务"),
            4, 0.7),

    /**
     * 未知错误补偿策略 - 反馈策略
     * 保守处理：记录详细日志、切换保守策略、通知监控系统
     */
    UNKNOWN("strat_unknown", "unknown", "feedback",
            List.of("记录详细日志", "切换保守策略", "通知监控系统"),
            5, 0.5);

    /**
     * 策略唯一标识
     */
    private final String strategyId;

    /**
     * 适用的错误类型标识
     */
    private final String errorType;

    /**
     * 策略类型（feedforward/feedback/hybrid）
     */
    private final String strategyType;

    /**
     * 补偿动作列表，按顺序执行
     */
    private final List<String> actions;

    /**
     * 优先级（1-5，1为最高优先级）
     */
    private final int priority;

    /**
     * 置信度（0.0~1.0，表示策略成功的概率估计）
     */
    private final double confidence;

    /**
     * 枚举构造函数
     *
     * @param strategyId   策略唯一标识
     * @param errorType    适用的错误类型
     * @param strategyType 策略类型（feedforward/feedback/hybrid）
     * @param actions      补偿动作列表
     * @param priority     优先级（1-5）
     * @param confidence   置信度（0.0-1.0）
     */
    CompensationStrategy(String strategyId, String errorType, String strategyType,
                         List<String> actions, int priority, double confidence) {
        this.strategyId = strategyId;
        this.errorType = errorType;
        this.strategyType = strategyType;
        this.actions = actions != null ? List.copyOf(actions) : List.of();
        this.priority = priority;
        this.confidence = Math.max(0.0, Math.min(1.0, confidence));
    }

    /**
     * 获取策略唯一标识
     *
     * @return 策略唯一标识
     */
    public String getStrategyId() {
        return strategyId;
    }

    /**
     * 获取适用的错误类型
     *
     * @return 错误类型
     */
    public String getErrorType() {
        return errorType;
    }

    /**
     * 获取策略类型
     *
     * @return 策略类型（feedforward/feedback/hybrid）
     */
    public String getStrategyType() {
        return strategyType;
    }

    /**
     * 获取补偿动作列表（不可变视图）
     *
     * @return 补偿动作列表
     */
    public List<String> getActions() {
        return actions;
    }

    /**
     * 获取优先级
     *
     * @return 优先级（1-5）
     */
    public int getPriority() {
        return priority;
    }

    /**
     * 获取置信度
     *
     * @return 置信度（0.0-1.0）
     */
    public double getConfidence() {
        return confidence;
    }

    /**
     * 判断是否为高优先级策略
     *
     * @return 如果优先级 <= 2 则返回 true
     */
    public boolean isHighPriority() {
        return priority <= 2 && priority > 0;
    }

    /**
     * 判断是否为高置信度策略
     *
     * @return 如果置信度 >= 0.8 则返回 true
     */
    public boolean isHighConfidence() {
        return confidence >= 0.8;
    }

    /**
     * 判断是否为前馈补偿策略
     *
     * @return 如果为前馈补偿则返回 true
     */
    public boolean isFeedforward() {
        return "feedforward".equalsIgnoreCase(strategyType);
    }

    /**
     * 判断是否为反馈补偿策略
     *
     * @return 如果为反馈补偿则返回 true
     */
    public boolean isFeedback() {
        return "feedback".equalsIgnoreCase(strategyType);
    }

    /**
     * 判断是否为混合补偿策略
     *
     * @return 如果为混合补偿则返回 true
     */
    public boolean isHybrid() {
        return "hybrid".equalsIgnoreCase(strategyType);
    }

    /**
     * 根据错误类型查找对应的补偿策略
     *
     * @param errorType 错误类型
     * @return 对应的补偿策略，未匹配则返回 UNKNOWN
     */
    public static CompensationStrategy fromErrorType(String errorType) {
        if (errorType == null) {
            return UNKNOWN;
        }
        switch (errorType.toLowerCase()) {
            case "timeout":
                return TIMEOUT;
            case "memory_error":
                return MEMORY_ERROR;
            case "syntax_error":
                return SYNTAX_ERROR;
            case "network_error":
                return NETWORK_ERROR;
            default:
                return UNKNOWN;
        }
    }

    @Override
    public String toString() {
        return name() + "{" +
                "strategyId='" + strategyId + '\'' +
                ", errorType='" + errorType + '\'' +
                ", strategyType='" + strategyType + '\'' +
                ", priority=" + priority +
                ", confidence=" + confidence +
                '}';
    }
}
