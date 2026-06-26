package com.weiransoft.woagent.core.soul;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Soul 生命周期钩子接口
 * 用于在灵魂状态变化时通知外部组件
 * 实现此接口的组件可以感知 Soul 的状态变化，如情感变化、记忆激活等
 *
 * 主要用途：
 * - Agent Loop 可以感知 Soul 的情感状态变化
 * - 监控系统可以记录灵魂状态变化历史
 * - 上下文管理器可以根据情感状态调整上下文
 *
 * 使用示例：
 * ```java
 * SoulEngine engine = new SoulEngine();
 * engine.registerLifecycleHook(new SoulLifecycleHook() {
 *     @Override
 *     public void onEmotionChanged(Soul soul, EmotionalState newState) {
 *         logger.info("Soul {} 情感变化: {}", soul.getSoulId(), newState.getPrimary());
 *     }
 * });
 * ```
 */
public interface SoulLifecycleHook {

    Logger log = LoggerFactory.getLogger(SoulLifecycleHook.class);

    /**
     * 在 Agent 执行前调用
     * 此时 Soul 已准备好，但还未开始处理用户输入
     *
     * @param soul 灵魂实例
     */
    default void onBeforeAgent(Soul soul) {
        log.debug("onBeforeAgent: soulId={}", soul != null ? soul.getSoulId() : "null");
    }

    /**
     * 在 Agent 执行后调用
     * 此时已处理完用户输入，可以进行清理或记录
     *
     * @param soul 灵魂实例
     */
    default void onAfterAgent(Soul soul) {
        log.debug("onAfterAgent: soulId={}", soul != null ? soul.getSoulId() : "null");
    }

    /**
     * 当情感状态发生变化时调用
     *
     * @param soul 灵魂实例
     * @param newState 新的情感状态
     */
    default void onEmotionChanged(Soul soul, EmotionalState newState) {
        log.debug("onEmotionChanged: soulId={}, emotion={}",
                soul != null ? soul.getSoulId() : "null",
                newState != null ? newState.getPrimary() : "null");
    }

    /**
     * 当系统提示词生成后调用
     *
     * @param soul 灵魂实例
     * @param prompt 生成的系统提示词
     */
    default void onPromptGenerated(Soul soul, String prompt) {
        log.debug("onPromptGenerated: soulId={}, promptLength={}",
                soul != null ? soul.getSoulId() : "null",
                prompt != null ? prompt.length() : 0);
    }

    /**
     * 当记忆被激活时调用
     *
     * @param soul 灵魂实例
     * @param activatedMemory 被激活的记忆（可能为null）
     */
    default void onMemoryActivated(Soul soul, MemoryImprint activatedMemory) {
        log.debug("onMemoryActivated: soulId={}, memory={}",
                soul != null ? soul.getSoulId() : "null",
                activatedMemory != null ? activatedMemory.getId() : "null");
    }
}