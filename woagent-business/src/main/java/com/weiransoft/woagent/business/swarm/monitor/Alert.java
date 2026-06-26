package com.weiransoft.woagent.business.swarm.monitor;

import java.time.Instant;

/**
 * 告警
 */
public class Alert {

    private final String alertId;
    private final String ruleId;
    private final String metricName;
    private final double value;
    private final double threshold;
    private final Instant triggeredAt;
    private Instant clearedAt;

    public Alert(String alertId, String ruleId, String metricName,
                 double value, double threshold, Instant triggeredAt) {
        this.alertId = alertId;
        this.ruleId = ruleId;
        this.metricName = metricName;
        this.value = value;
        this.threshold = threshold;
        this.triggeredAt = triggeredAt;
    }

    public boolean isActive() {
        return clearedAt == null;
    }

    // Getters and Setters
    public String getAlertId() { return alertId; }
    public String getRuleId() { return ruleId; }
    public String getMetricName() { return metricName; }
    public double getValue() { return value; }
    public double getThreshold() { return threshold; }
    public Instant getTriggeredAt() { return triggeredAt; }
    public Instant getClearedAt() { return clearedAt; }
    public void setClearedAt(Instant clearedAt) { this.clearedAt = clearedAt; }
}
