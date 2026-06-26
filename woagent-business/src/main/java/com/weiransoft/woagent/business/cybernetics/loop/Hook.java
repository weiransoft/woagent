package com.weiransoft.woagent.business.cybernetics.loop;

/**
 * Cybernetics 闭环 Hook 接口
 *
 * SmartAgent 主循环的 7 个标准 Hook 都实现此接口，
 * 组合为责任链（HookChain）后按阶段、按 order 触发。
 *
 * 实现要求：
 * <ul>
 *   <li>execute() 抛出异常时由 HookChain 隔离（不影响后续 Hook）</li>
 *   <li>execute() 耗时应控制在 5ms 以内（POST_ACTION/COMPLETION 允许更久）</li>
 *   <li>execute() 应该是无状态的；如需状态，存到 HookContext.attributes</li>
 *   <li>isEnabled() 支持配置驱动的热更新</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
public interface Hook {

    /**
     * 触发的阶段
     */
    HookPhase phase();

    /**
     * Hook 名称（用于日志和指标标签）
     */
    String name();

    /**
     * 执行顺序（同 phase 内 order 升序）
     */
    int order();

    /**
     * 是否启用（结合配置可热更新）
     */
    boolean isEnabled();

    /**
     * 执行 Hook
     *
     * @param context 共享上下文
     * @return 执行结果
     * @throws Exception 异常将由 HookChain 隔离
     */
    HookOutcome execute(HookContext context) throws Exception;
}
