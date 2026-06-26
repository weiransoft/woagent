package com.weiransoft.woagent.business.cybernetics;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Guard验证结果实体
 *
 * 表示执行前预验证（preValidate）的完整结果，
 * 包含验证是否通过、违规列表、推荐补偿策略和风险等级。
 *
 * 该实体由 GuardService.preValidate() 方法生成，
 * 用于指导后续执行策略的选择和风险控制。
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public class GuardValidationResult {

    /**
     * 验证是否通过
     * true 表示所有验证规则均通过，false 表示存在违规项
     */
    private boolean passed;

    /**
     * 违规列表
     * 包含 Karpathy 原则验证和业务规则检查中发现的所有违规项
     */
    private List<ValidationViolation> violations;

    /**
     * 推荐的补偿策略列表
     * 根据违规类型和风险等级推荐的补偿策略，用于降低执行风险
     */
    private List<CompensationStrategy> compensations;

    /**
     * 风险等级
     * 基于违规严重程度综合评估得出的风险等级
     */
    private RiskLevel riskLevel;

    /**
     * 默认构造函数
     * 初始化空列表和默认风险等级
     */
    public GuardValidationResult() {
        this.violations = new ArrayList<>();
        this.compensations = new ArrayList<>();
        this.riskLevel = RiskLevel.LOW;
    }

    /**
     * 全参数构造函数
     *
     * @param passed        验证是否通过
     * @param violations    违规列表
     * @param compensations 推荐补偿策略列表
     * @param riskLevel     风险等级
     */
    public GuardValidationResult(boolean passed,
                                 List<ValidationViolation> violations,
                                 List<CompensationStrategy> compensations,
                                 RiskLevel riskLevel) {
        this.passed = passed;
        this.violations = violations != null ? new ArrayList<>(violations) : new ArrayList<>();
        this.compensations = compensations != null ? new ArrayList<>(compensations) : new ArrayList<>();
        this.riskLevel = riskLevel != null ? riskLevel : RiskLevel.LOW;
    }

    /**
     * 创建验证通过的结果
     *
     * @return 验证通过的 GuardValidationResult
     */
    public static GuardValidationResult success() {
        return new GuardValidationResult(true, Collections.emptyList(), Collections.emptyList(), RiskLevel.LOW);
    }

    /**
     * 创建验证失败的结果
     *
     * @param violations    违规列表
     * @param compensations 推荐补偿策略
     * @param riskLevel     风险等级
     * @return 验证失败的 GuardValidationResult
     */
    public static GuardValidationResult failure(List<ValidationViolation> violations,
                                                List<CompensationStrategy> compensations,
                                                RiskLevel riskLevel) {
        return new GuardValidationResult(false, violations, compensations, riskLevel);
    }

    /**
     * 获取验证是否通过
     *
     * @return true 表示验证通过，false 表示验证失败
     */
    public boolean isPassed() {
        return passed;
    }

    /**
     * 设置验证是否通过
     *
     * @param passed 验证是否通过
     */
    public void setPassed(boolean passed) {
        this.passed = passed;
    }

    /**
     * 获取违规列表（不可变视图）
     *
     * @return 违规列表的不可变视图
     */
    public List<ValidationViolation> getViolations() {
        return Collections.unmodifiableList(violations);
    }

    /**
     * 设置违规列表
     *
     * @param violations 违规列表
     */
    public void setViolations(List<ValidationViolation> violations) {
        this.violations = violations != null ? new ArrayList<>(violations) : new ArrayList<>();
    }

    /**
     * 添加单个违规项
     *
     * @param violation 违规项
     */
    public void addViolation(ValidationViolation violation) {
        if (violation != null) {
            this.violations.add(violation);
        }
    }

    /**
     * 获取推荐补偿策略列表（不可变视图）
     *
     * @return 补偿策略列表的不可变视图
     */
    public List<CompensationStrategy> getCompensations() {
        return Collections.unmodifiableList(compensations);
    }

    /**
     * 设置推荐补偿策略列表
     *
     * @param compensations 补偿策略列表
     */
    public void setCompensations(List<CompensationStrategy> compensations) {
        this.compensations = compensations != null ? new ArrayList<>(compensations) : new ArrayList<>();
    }

    /**
     * 添加单个补偿策略
     *
     * @param compensation 补偿策略
     */
    public void addCompensation(CompensationStrategy compensation) {
        if (compensation != null) {
            this.compensations.add(compensation);
        }
    }

    /**
     * 获取风险等级
     *
     * @return 风险等级
     */
    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    /**
     * 设置风险等级
     *
     * @param riskLevel 风险等级
     */
    public void setRiskLevel(RiskLevel riskLevel) {
        this.riskLevel = riskLevel != null ? riskLevel : RiskLevel.LOW;
    }

    /**
     * 判断是否存在严重违规（CRITICAL 或 HIGH 级别）
     *
     * @return 如果存在严重违规则返回 true
     */
    public boolean hasSevereViolations() {
        return violations.stream()
                .anyMatch(v -> v.getSeverity() == Severity.CRITICAL || v.getSeverity() == Severity.HIGH);
    }

    /**
     * 获取违规数量
     *
     * @return 违规数量
     */
    public int getViolationCount() {
        return violations.size();
    }

    /**
     * 获取补偿策略数量
     *
     * @return 补偿策略数量
     */
    public int getCompensationCount() {
        return compensations.size();
    }

    @Override
    public String toString() {
        return "GuardValidationResult{" +
                "passed=" + passed +
                ", violations=" + violations.size() +
                ", compensations=" + compensations.size() +
                ", riskLevel=" + riskLevel +
                '}';
    }
}
