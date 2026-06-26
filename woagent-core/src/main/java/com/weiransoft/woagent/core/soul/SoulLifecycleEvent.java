package com.weiransoft.woagent.core.soul;

/**
 * Soul 生命周期事件枚举
 * 定义 Soul 生命周期中可能发生的事件类型
 */
public enum SoulLifecycleEvent {

    /**
     * Agent 执行前事件
     * 在 Soul 开始处理用户输入之前触发
     */
    BEFORE_AGENT,

    /**
     * Agent 执行后事件
     * 在 Soul 完成用户输入处理之后触发
     */
    AFTER_AGENT,

    /**
     * 情感状态变化事件
     * 当 Soul 的情感状态发生变化时触发
     */
    EMOTION_CHANGED,

    /**
     * 系统提示词生成事件
     * 当 Soul 生成系统提示词后触发
     */
    PROMPT_GENERATED,

    /**
     * 记忆激活事件
     * 当 Soul 激活相关记忆时触发
     */
    MEMORY_ACTIVATED
}