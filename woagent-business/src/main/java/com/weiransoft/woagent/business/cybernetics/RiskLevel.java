package com.weiransoft.woagent.business.cybernetics;

/**
 * 风险等级枚举
 *
 * 用于标识守护验证和异常检测中的风险严重程度，
 * 按照从低到高的顺序排列，支持风险等级比较。
 *
 * 风险等级定义：
 * - LOW: 低风险，可正常执行，无需额外干预
 * - MEDIUM: 中风险，需关注但可继续执行，建议增加监控
 * - HIGH: 高风险，建议暂停或采用保守策略，需人工审核
 * - CRITICAL: 严重风险，必须暂停执行，需立即人工介入
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public enum RiskLevel {

    /**
     * 低风险 - 可正常执行，无需额外干预
     */
    LOW(1, "低风险", "可正常执行，无需额外干预"),

    /**
     * 中风险 - 需关注但可继续执行，建议增加监控
     */
    MEDIUM(2, "中风险", "需关注但可继续执行，建议增加监控"),

    /**
     * 高风险 - 建议暂停或采用保守策略，需人工审核
     */
    HIGH(3, "高风险", "建议暂停或采用保守策略，需人工审核"),

    /**
     * 严重风险 - 必须暂停执行，需立即人工介入
     */
    CRITICAL(4, "严重风险", "必须暂停执行，需立即人工介入");

    /**
     * 风险等级数值，用于等级比较
     */
    private final int level;

    /**
     * 风险等级显示名称
     */
    private final String displayName;

    /**
     * 风险等级描述
     */
    private final String description;

    /**
     * 构造函数
     *
     * @param level       风险等级数值
     * @param displayName 显示名称
     * @param description 描述信息
     */
    RiskLevel(int level, String displayName, String description) {
        this.level = level;
        this.displayName = displayName;
        this.description = description;
    }

    /**
     * 获取风险等级数值
     *
     * @return 风险等级数值
     */
    public int getLevel() {
        return level;
    }

    /**
     * 获取风险等级显示名称
     *
     * @return 显示名称
     */
    public String getDisplayName() {
        return displayName;
    }

    /**
     * 获取风险等级描述
     *
     * @return 描述信息
     */
    public String getDescription() {
        return description;
    }

    /**
     * 判断当前风险等级是否高于或等于指定风险等级
     *
     * @param other 待比较的风险等级
     * @return 如果当前等级高于或等于指定等级则返回 true
     */
    public boolean isAtLeast(RiskLevel other) {
        return this.level >= other.level;
    }

    /**
     * 从两个风险等级中选择较高的一个
     *
     * @param a 第一个风险等级
     * @param b 第二个风险等级
     * @return 较高的风险等级
     */
    public static RiskLevel max(RiskLevel a, RiskLevel b) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        return a.level >= b.level ? a : b;
    }
}
