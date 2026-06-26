package com.weiransoft.woagent.business.swarm.monitor;

import java.time.Duration;
import java.time.Instant;

/**
 * 告警规则
 */
public class AlertRule {

    private final String ruleId;
    private final String metricName;
    private final PerformanceMonitor.AlertCondition condition;
    private final double threshold;
    private final Duration duration;
    private final Instant createdAt;

    public AlertRule(String ruleId, String metricName, 
                     PerformanceMonitor.AlertCondition condition,
                     double threshold, Duration duration) {
        this.ruleId = ruleId;
        this.metricName = metricName;
        this.condition = condition;
        this.threshold = threshold;
        this.duration = duration;
        this.createdAt = Instant.now();
    }

    // Getters
    public String getRuleId() { return ruleId; }
    public String getMetricName() { return metricName; }
    public PerformanceMonitor.AlertCondition getCondition() { return condition; }
    public double getThreshold() { return threshold; }
    public Duration getDuration() { return duration; }
    public Instant getCreatedAt() { return createdAt; }
}
