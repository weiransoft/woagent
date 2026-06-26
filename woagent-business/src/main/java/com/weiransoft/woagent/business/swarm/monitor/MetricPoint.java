package com.weiransoft.woagent.business.swarm.monitor;

import java.time.Instant;

/**
 * 指标数据点
 */
public class MetricPoint {

    private final String metricName;
    private final double value;
    private final Instant timestamp;

    public MetricPoint(String metricName, double value, Instant timestamp) {
        this.metricName = metricName;
        this.value = value;
        this.timestamp = timestamp;
    }

    public String getMetricName() { return metricName; }
    public double getValue() { return value; }
    public Instant getTimestamp() { return timestamp; }
}
