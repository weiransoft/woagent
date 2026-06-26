package com.weiransoft.woagent.business.cybernetics;

import java.time.Instant;
import java.util.Objects;

/**
 * 异常告警实体
 *
 * 表示异常模式检测中发现的告警信息，
 * 包含告警标识、异常模式类型、描述、严重程度和推荐操作。
 *
 * 该实体由 GuardService.detectAnomalies() 方法生成，
 * 用于通知监控系统或人工介入处理异常情况。
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-05-25
 */
public class AnomalyAlert {

    /**
     * 告警唯一标识
     * 格式：alert_{timestamp}_{sequence}，确保全局唯一
     */
    private String alertId;

    /**
     * 异常模式类型
     * 如：repeated_timeout（重复超时）、error_concentration（错误集中）、memory_leak（内存泄漏）
     */
    private String patternType;

    /**
     * 告警描述
     * 详细说明异常的具体表现和影响
     */
    private String description;

    /**
     * 严重程度
     * 标识告警的严重级别，用于优先级排序
     */
    private Severity severity;

    /**
     * 推荐操作
     * 针对该异常的推荐处理措施
     */
    private String recommendedAction;

    /**
     * 检测时间
     * 告警被检测到的时间戳
     */
    private Instant detectedAt;

    /**
     * 默认构造函数
     */
    public AnomalyAlert() {
        this.detectedAt = Instant.now();
    }

    /**
     * 全参数构造函数
     *
     * @param alertId          告警唯一标识
     * @param patternType      异常模式类型
     * @param description      告警描述
     * @param severity         严重程度
     * @param recommendedAction 推荐操作
     * @param detectedAt       检测时间
     */
    public AnomalyAlert(String alertId,
                        String patternType,
                        String description,
                        Severity severity,
                        String recommendedAction,
                        Instant detectedAt) {
        this.alertId = alertId;
        this.patternType = patternType;
        this.description = description;
        this.severity = severity;
        this.recommendedAction = recommendedAction;
        this.detectedAt = detectedAt != null ? detectedAt : Instant.now();
    }

    /**
     * 获取告警唯一标识
     *
     * @return 告警ID
     */
    public String getAlertId() {
        return alertId;
    }

    /**
     * 设置告警唯一标识
     *
     * @param alertId 告警ID
     */
    public void setAlertId(String alertId) {
        this.alertId = alertId;
    }

    /**
     * 获取异常模式类型
     *
     * @return 异常模式类型
     */
    public String getPatternType() {
        return patternType;
    }

    /**
     * 设置异常模式类型
     *
     * @param patternType 异常模式类型
     */
    public void setPatternType(String patternType) {
        this.patternType = patternType;
    }

    /**
     * 获取告警描述
     *
     * @return 告警描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置告警描述
     *
     * @param description 告警描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取严重程度
     *
     * @return 严重程度
     */
    public Severity getSeverity() {
        return severity;
    }

    /**
     * 设置严重程度
     *
     * @param severity 严重程度
     */
    public void setSeverity(Severity severity) {
        this.severity = severity;
    }

    /**
     * 获取推荐操作
     *
     * @return 推荐操作
     */
    public String getRecommendedAction() {
        return recommendedAction;
    }

    /**
     * 设置推荐操作
     *
     * @param recommendedAction 推荐操作
     */
    public void setRecommendedAction(String recommendedAction) {
        this.recommendedAction = recommendedAction;
    }

    /**
     * 获取检测时间
     *
     * @return 检测时间
     */
    public Instant getDetectedAt() {
        return detectedAt;
    }

    /**
     * 设置检测时间
     *
     * @param detectedAt 检测时间
     */
    public void setDetectedAt(Instant detectedAt) {
        this.detectedAt = detectedAt;
    }

    /**
     * 判断该告警是否为严重告警
     *
     * @return 如果严重程度为 CRITICAL 或 HIGH 则返回 true
     */
    public boolean isCritical() {
        return severity == Severity.CRITICAL || severity == Severity.HIGH;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (o == null || getClass() != o.getClass()) {
            return false;
        }
        AnomalyAlert that = (AnomalyAlert) o;
        return Objects.equals(alertId, that.alertId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(alertId);
    }

    @Override
    public String toString() {
        return "AnomalyAlert{" +
                "alertId='" + alertId + '\'' +
                ", patternType='" + patternType + '\'' +
                ", severity=" + severity +
                ", detectedAt=" + detectedAt +
                '}';
    }
}
