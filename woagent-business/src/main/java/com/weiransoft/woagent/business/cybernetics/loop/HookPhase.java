package com.weiransoft.woagent.business.cybernetics.loop;

/**
 * Cybernetics 闭环 Hook 触发阶段枚举
 *
 * 定义 SmartAgent 主循环的 7 个标准 Hook 触发点，覆盖
 * 「观察 → 决策 → 执行 → 验证 → 学习 → 调优」全流程。
 *
 * 各阶段语义：
 * <ul>
 *   <li>PRE_TASK：任务开始前 - 加载经验、调参、选择策略</li>
 *   <li>PRE_DECISION：决策前 - 验证用户输入与上下文</li>
 *   <li>POST_DECISION：决策后 - 验证 LLM 生成的执行计划</li>
 *   <li>PRE_ACTION：动作前 - 验证单个步骤合法性</li>
 *   <li>POST_ACTION：动作后 - 验证步骤执行结果</li>
 *   <li>FAILURE：失败 - 触发失败学习</li>
 *   <li>COMPLETION：完成 - 评估 + 写经验 + Prompt 进化</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
public enum HookPhase {
    /** 任务开始前 */
    PRE_TASK("pre_task", "任务开始前 - 加载经验、调参、选择策略"),
    /** 决策前 */
    PRE_DECISION("pre_decision", "决策前 - 验证用户输入与上下文"),
    /** 决策后 */
    POST_DECISION("post_decision", "决策后 - 验证 LLM 生成的执行计划"),
    /** 动作前 */
    PRE_ACTION("pre_action", "动作前 - 验证单个步骤合法性"),
    /** 动作后 */
    POST_ACTION("post_action", "动作后 - 验证步骤执行结果"),
    /** 失败 */
    FAILURE("failure", "失败 - 触发失败学习"),
    /** 完成 */
    COMPLETION("completion", "完成 - 评估 + 写经验 + Prompt 进化");

    private final String code;
    private final String description;

    HookPhase(String code, String description) {
        this.code = code;
        this.description = description;
    }

    public String getCode() {
        return code;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return code;
    }
}
