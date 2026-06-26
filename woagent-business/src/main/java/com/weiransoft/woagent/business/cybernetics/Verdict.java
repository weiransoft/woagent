package com.weiransoft.woagent.business.cybernetics;

/**
 * 评估判定枚举
 *
 * 表示评估器对内容质量的最终判定结果，
 * 支持 APPROVED/NEEDS_IMPROVEMENT/REJECTED 三种判定。
 *
 * 判定规则：
 * - APPROVED: 综合评分 >= approvedThreshold（默认80）
 * - NEEDS_IMPROVEMENT: 综合评分 >= improvementThreshold（默认60）且 < approvedThreshold
 * - REJECTED: 综合评分 < improvementThreshold
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public enum Verdict {

    /**
     * 通过：内容质量达标
     */
    APPROVED("通过", true),

    /**
     * 需要改进：内容未达标但可以通过迭代改进
     */
    NEEDS_IMPROVEMENT("需要改进", false),

    /**
     * 拒绝：内容质量严重不达标
     */
    REJECTED("拒绝", false),

    /**
     * 失败：等同于 REJECTED，用于反馈控制环中表示执行失败
     * 这是 REJECTED 的别名，语义上更强调执行结果而非质量判定
     */
    FAIL("失败", false);

    /** 判定中文描述 */
    private final String description;

    /** 是否视为通过 */
    private final boolean passing;

    Verdict(String description, boolean passing) {
        this.description = description;
        this.passing = passing;
    }

    /**
     * 获取判定中文描述
     *
     * @return 中文描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 判断该判定是否视为通过
     *
     * @return 如果视为通过返回 true
     */
    public boolean isPassing() {
        return passing;
    }

    /**
     * 根据评分和阈值自动判定（双阈值版本）
     *
     * @param score 评分（0-100）
     * @param threshold 达标阈值
     * @return 判定结果
     */
    public static Verdict fromScore(double score, double threshold) {
        return fromScore(score, threshold, threshold * 0.6);
    }

    /**
     * 根据评分和双阈值自动判定
     *
     * 判定规则：
     * - score >= approvedThreshold → APPROVED
     * - score >= improvementThreshold → NEEDS_IMPROVEMENT
     * - score < improvementThreshold → REJECTED
     *
     * @param score 评分（0-100）
     * @param approvedThreshold 通过阈值
     * @param improvementThreshold 改进阈值
     * @return 判定结果
     */
    public static Verdict fromScore(double score, double approvedThreshold, double improvementThreshold) {
        if (score >= approvedThreshold) {
            return APPROVED;
        } else if (score >= improvementThreshold) {
            return NEEDS_IMPROVEMENT;
        } else {
            return REJECTED;
        }
    }
}
