package com.weiransoft.woagent.business.longtask.enums;

/**
 * 任务优先级枚举
 * 定义任务项的处理优先级，数值越小优先级越高
 *
 * @author QA测试专家
 * @version 1.0.0
 * @since 2026-03-30
 */
public enum TaskPriority {

    /**
     * 紧急重要 - 优先级最高，需要立即处理
     */
    CRITICAL(1),

    /**
     * 高优先级 - 需要尽快处理
     */
    HIGH(2),

    /**
     * 中优先级 - 正常处理
     */
    MEDIUM(3),

    /**
     * 低优先级 - 可以稍后处理
     */
    LOW(4);

    private final int value;

    /**
     * 构造函数
     *
     * @param value 优先级数值
     */
    TaskPriority(int value) {
        this.value = value;
    }

    /**
     * 获取优先级数值
     *
     * @return 优先级数值，数值越小优先级越高
     */
    public int getValue() {
        return value;
    }

    /**
     * 比较两个优先级的数值大小
     *
     * @param a 第一个优先级
     * @param b 第二个优先级
     * @return 如果a比b优先级高返回负数，相等返回0，否则返回正数
     */
    public static int comparePriority(TaskPriority a, TaskPriority b) {
        return a.value - b.value;
    }

    /**
     * 检查是否为高优先级
     *
     * @return 如果是CRITICAL或HIGH则返回true
     */
    public boolean isHighPriority() {
        return this == CRITICAL || this == HIGH;
    }

    /**
     * 检查是否为紧急
     *
     * @return 如果是CRITICAL则返回true
     */
    public boolean isCritical() {
        return this == CRITICAL;
    }
}