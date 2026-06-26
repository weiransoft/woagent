package com.weiransoft.woagent.business.swarm.monitor;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.DoubleAdder;

/**
 * 指标
 * 表示一个性能指标
 */
public class Metric {

    private final String name;
    private final PerformanceMonitor.MetricType type;
    private final String description;
    private final DoubleAdder value;
    private final AtomicLong count;
    private final Instant createdAt;

    public Metric(String name, PerformanceMonitor.MetricType type, String description) {
        this.name = name;
        this.type = type;
        this.description = description;
        this.value = new DoubleAdder();
        this.count = new AtomicLong(0);
        this.createdAt = Instant.now();
    }

    public void record(double v) {
        if (type == PerformanceMonitor.MetricType.COUNTER) {
            value.add(v);
        } else {
            value.reset();
            value.add(v);
        }
        count.incrementAndGet();
    }

    public void increment(double delta) {
        value.add(delta);
        count.incrementAndGet();
    }

    public double getValue() {
        return value.sum();
    }

    // Getters
    public String getName() { return name; }
    public PerformanceMonitor.MetricType getType() { return type; }
    public String getDescription() { return description; }
    public long getCount() { return count.get(); }
    public Instant getCreatedAt() { return createdAt; }
}
