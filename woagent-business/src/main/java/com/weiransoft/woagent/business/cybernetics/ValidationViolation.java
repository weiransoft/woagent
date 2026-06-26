package com.weiransoft.woagent.business.cybernetics;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 验证违规记录
 *
 * 记录 Karpathy 原则验证或 Guard 预验证中发现的违规项，
 * 包含违规原则、严重级别、描述、建议修复方案等信息。
 *
 * 该实体同时支持两种使用场景：
 * 1. KarpathyValidator 验证场景 - 使用 ruleId/title/description 字段
 * 2. GuardService/EvaluatorService 场景 - 使用 principle/suggestion 字段
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public class ValidationViolation {

    /** 违规规则标识，如 "rule_content_empty"、"KARPATHY_01" 等 */
    private String ruleId;

    /** 违规标题，简要描述违规内容 */
    private String title;

    /** 违规详细描述 */
    private String description;

    /** 严重程度 */
    private Severity severity;

    /** 违反的原则名称（如 ThinkBeforeCoding、SimplicityFirst 等），EvaluatorService 使用 */
    private String principle;

    /** 建议修复方案，EvaluatorService 使用 */
    private String suggestion;

    /** 违规来源（如 task_description、code_review、checkpoint 等） */
    private String source;

    /** 违规发现时间 */
    private Instant detectedAt;

    /** 附加上下文信息 */
    private Map<String, Object> context;

    /** 关联的修复动作列表 */
    private List<String> remediationActions;

    /** 违规位置信息（可选，如文件路径、行号等） */
    private String location;

    /**
     * 默认构造函数
     */
    public ValidationViolation() {
        this.detectedAt = Instant.now();
        this.context = new HashMap<>();
        this.remediationActions = new ArrayList<>();
    }

    /**
     * GuardService 场景构造函数
     *
     * @param ruleId 违规规则标识
     * @param title 违规标题
     * @param description 违规详细描述
     * @param severity 严重程度
     */
    public ValidationViolation(String ruleId, String title, String description, Severity severity) {
        this();
        this.ruleId = ruleId;
        this.title = title;
        this.description = description;
        this.severity = severity;
        this.principle = title;
    }

    /**
     * EvaluatorService 场景构造函数
     *
     * @param principle 违反的原则名称
     * @param severity 严重程度
     * @param description 违规描述
     * @param suggestion 建议修复方案
     */
    public ValidationViolation(String principle, Severity severity, String description, String suggestion) {
        this();
        this.principle = principle;
        this.severity = severity;
        this.description = description;
        this.suggestion = suggestion;
        this.ruleId = principle;
        this.title = principle;
    }

    /**
     * 判断该违规是否为严重违规（CRITICAL 或 HIGH 或 ERROR）
     *
     * @return 如果为严重违规返回 true
     */
    public boolean isCritical() {
        return severity != null
                && (severity == Severity.CRITICAL || severity == Severity.HIGH || severity == Severity.ERROR);
    }

    /**
     * 判断是否为阻断级别违规
     *
     * @return 如果严重程度为 CRITICAL 或 HIGH 或 ERROR，返回 true
     */
    public boolean isBlocking() {
        return isCritical();
    }

    /**
     * 添加修复动作
     *
     * @param action 修复动作描述
     */
    public void addRemediationAction(String action) {
        this.remediationActions.add(action);
    }

    /**
     * 添加上下文信息
     *
     * @param key 上下文键
     * @param value 上下文值
     */
    public void addContext(String key, Object value) {
        this.context.put(key, value);
    }

    /**
     * 创建带位置信息的违规副本
     *
     * @param location 新的位置信息
     * @return 包含新位置信息的违规实例
     */
    public ValidationViolation withLocation(String location) {
        ValidationViolation copy = new ValidationViolation(
                this.ruleId, this.title, this.description, this.severity
        );
        copy.principle = this.principle;
        copy.suggestion = this.suggestion;
        copy.source = this.source;
        copy.location = location;
        copy.context = new HashMap<>(this.context);
        copy.remediationActions = new ArrayList<>(this.remediationActions);
        return copy;
    }

    // ==================== Getters and Setters ====================

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String ruleId) {
        this.ruleId = ruleId;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Severity getSeverity() {
        return severity;
    }

    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    public String getPrinciple() {
        return principle;
    }

    public void setPrinciple(String principle) {
        this.principle = principle;
    }

    public String getSuggestion() {
        return suggestion;
    }

    public void setSuggestion(String suggestion) {
        this.suggestion = suggestion;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public Instant getDetectedAt() {
        return detectedAt;
    }

    public void setDetectedAt(Instant detectedAt) {
        this.detectedAt = detectedAt;
    }

    public Map<String, Object> getContext() {
        return context;
    }

    public void setContext(Map<String, Object> context) {
        this.context = context;
    }

    public List<String> getRemediationActions() {
        return remediationActions;
    }

    public void setRemediationActions(List<String> remediationActions) {
        this.remediationActions = remediationActions;
    }

    public String getLocation() {
        return location;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        ValidationViolation that = (ValidationViolation) o;
        return Objects.equals(ruleId, that.ruleId)
                && Objects.equals(description, that.description)
                && severity == that.severity;
    }

    @Override
    public int hashCode() {
        return Objects.hash(ruleId, description, severity);
    }

    @Override
    public String toString() {
        return "ValidationViolation{"
                + "ruleId='" + ruleId + '\''
                + ", title='" + title + '\''
                + ", severity=" + severity
                + ", description='" + description + '\''
                + '}';
    }
}
