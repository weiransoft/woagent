package com.weiransoft.woagent.business.cybernetics;

/**
 * 严重程度枚举
 *
 * 用于标识验证违规和异常告警的严重级别，
 * 按照从低到高的顺序排列。
 *
 * 严重程度定义：
 * - INFO: 信息级别，仅记录，不影响执行
 * - LOW: 低严重程度，可忽略或延后处理
 * - WARNING: 警告级别，需关注但不阻塞
 * - MEDIUM: 中等严重程度，建议处理
 * - ERROR: 错误级别，需要修正
 * - HIGH: 高严重程度，必须处理
 * - CRITICAL: 严重级别，必须立即处理，阻塞执行
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public enum Severity {

    /**
     * 信息级别 - 仅记录，不影响执行
     */
    INFO(1, "信息"),

    /**
     * 低严重程度 - 可忽略或延后处理
     */
    LOW(2, "低"),

    /**
     * 警告级别 - 需关注但不阻塞
     */
    WARNING(3, "警告"),

    /**
     * 中等严重程度 - 建议处理
     */
    MEDIUM(4, "中等"),

    /**
     * 错误级别 - 需要修正
     */
    ERROR(5, "错误"),

    /**
     * 高严重程度 - 必须处理
     */
    HIGH(6, "高"),

    /**
     * 严重级别 - 必须立即处理，阻塞执行
     */
    CRITICAL(7, "严重");

    /**
     * 严重程度数值，用于级别比较
     */
    private final int level;

    /**
     * 严重程度显示名称
     */
    private final String displayName;

    /**
     * 构造函数
     *
     * @param level       严重程度数值
     * @param displayName 显示名称
     */
    Severity(int level, String displayName) {
        this.level = level;
        this.displayName = displayName;
    }

    /**
     * 获取严重程度数值
     *
     * @return 严重程度数值
     */
    public int getLevel() {
        return level;
    }

    /**
     * 获取严重程度显示名称
     *
     * @return 显示名称
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * 判断当前严重程度是否高于或等于指定严重程度
     *
     * @param other 待比较的严重程度
     * @return 如果当前级别高于或等于指定级别则返回 true
     */
    public boolean isAtLeast(Severity other) {
        return this.level >= other.level;
    }
}
