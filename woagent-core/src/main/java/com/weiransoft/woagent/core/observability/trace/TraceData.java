package com.weiransoft.woagent.core.observability.trace;

import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 跟踪数据
 * 表示一个完整的跟踪链路，包含多个跨度（Span）
 */
public class TraceData implements Serializable {

    /**
     * 跟踪 ID
     */
    private final String traceId;

    /**
     * 跨度列表
     */
    private final List<SpanData> spans;

    /**
     * 开始时间
     */
    private Instant startTime;

    /**
     * 结束时间
     */
    private Instant endTime;

    /**
     * 跟踪状态
     */
    private TraceStatus status;

    /**
     * 跟踪属性
     */
    private Map<String, Object> attributes;

    /**
     * 构造方法
     *
     * @param traceId 跟踪 ID
     */
    public TraceData(String traceId) {
        this.traceId = traceId;
        this.spans = new ArrayList<>();
        this.status = TraceStatus.IN_PROGRESS;
        this.attributes = new HashMap<>();
    }

    /**
     * 跟踪状态枚举
     */
    public enum TraceStatus {
        IN_PROGRESS("进行中"),
        COMPLETED("已完成"),
        FAILED("失败"),
        CANCELLED("已取消");

        private final String displayName;

        TraceStatus(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    /**
     * 添加跨度
     *
     * @param span 跨度数据
     * @return 当前 TraceData 实例
     */
    public TraceData addSpan(SpanData span) {
        spans.add(span);
        updateTimestamps();
        return this;
    }

    /**
     * 更新时间戳
     */
    private void updateTimestamps() {
        if (!spans.isEmpty()) {
            startTime = spans.stream()
                    .map(SpanData::getStartTime)
                    .filter(t -> t != null)
                    .min(Instant::compareTo)
                    .orElse(startTime);
            endTime = spans.stream()
                    .map(SpanData::getEndTime)
                    .filter(t -> t != null)
                    .max(Instant::compareTo)
                    .orElse(endTime);
        }
    }

    /**
     * 设置跟踪状态
     *
     * @param status 跟踪状态
     * @return 当前 TraceData 实例
     */
    public TraceData setStatus(TraceStatus status) {
        this.status = status;
        return this;
    }

    /**
     * 设置跟踪属性
     *
     * @param key 属性键
     * @param value 属性值
     * @return 当前 TraceData 实例
     */
    public TraceData setAttribute(String key, Object value) {
        attributes.put(key, value);
        return this;
    }

    // Getters

    public String getTraceId() {
        return traceId;
    }

    public List<SpanData> getSpans() {
        return new ArrayList<>(spans);
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public TraceStatus getStatus() {
        return status;
    }

    public Map<String, Object> getAttributes() {
        return new HashMap<>(attributes);
    }

    /**
     * 设置开始时间
     *
     * @param startTime 开始时间
     * @return 当前 TraceData 实例
     */
    public TraceData setStartTime(Instant startTime) {
        this.startTime = startTime;
        return this;
    }

    /**
     * 设置结束时间
     *
     * @param endTime 结束时间
     * @return 当前 TraceData 实例
     */
    public TraceData setEndTime(Instant endTime) {
        this.endTime = endTime;
        return this;
    }

    /**
     * 获取跟踪持续时间（毫秒）
     *
     * @return 持续时间（毫秒），如果时间戳未设置则返回 null
     */
    public Long getDurationMs() {
        if (startTime != null && endTime != null) {
            return java.time.Duration.between(startTime, endTime).toMillis();
        }
        return null;
    }

    @Override
    public String toString() {
        return String.format("TraceData{traceId='%s', spanCount=%d, status=%s, duration=%dms}",
                traceId, spans.size(), status, getDurationMs());
    }
}
