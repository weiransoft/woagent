package com.weiransoft.woagent.core.observability.trace;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 跟踪查询
 * 用于查询和过滤跟踪数据
 */
public class TraceQuery {

    /**
     * 跟踪 ID（可选）
     */
    private String traceId;

    /**
     * 智能体 ID（可选）
     */
    private String agentId;

    /**
     * 会话 ID（可选）
     */
    private String sessionId;

    /**
     * 任务 ID（可选）
     */
    private String taskId;

    /**
     * 跨度名称（可选）
     */
    private String spanName;

    /**
     * 跨度类型（可选）
     */
    private SpanData.SpanType spanType;

    /**
     * 跨度状态（可选）
     */
    private SpanData.SpanStatus spanStatus;

    /**
     * 开始时间范围（可选）
     */
    private Instant startTimeFrom;
    private Instant startTimeTo;

    /**
     * 结束时间范围（可选）
     */
    private Instant endTimeFrom;
    private Instant endTimeTo;

    /**
     * 持续时间范围（毫秒，可选）
     */
    private Long minDurationMs;
    private Long maxDurationMs;

    /**
     * 跟踪状态（可选）
     */
    private TraceData.TraceStatus traceStatus;

    /**
     * 属性过滤（可选）
     */
    private Map<String, Object> attributeFilters;

    /**
     * 限制返回数量
     */
    private Integer limit;

    /**
     * 偏移量
     */
    private Integer offset;

    /**
     * 排序字段
     */
    private String sortBy;

    /**
     * 是否降序排序
     */
    private boolean sortDesc;

    /**
     * 构造方法
     */
    public TraceQuery() {
        this.attributeFilters = new HashMap<>();
        this.sortBy = "startTime";
        this.sortDesc = true;
    }

    // Setters

    public TraceQuery setTraceId(String traceId) {
        this.traceId = traceId;
        return this;
    }

    public TraceQuery setAgentId(String agentId) {
        this.agentId = agentId;
        return this;
    }

    public TraceQuery setSessionId(String sessionId) {
        this.sessionId = sessionId;
        return this;
    }

    public TraceQuery setTaskId(String taskId) {
        this.taskId = taskId;
        return this;
    }

    public TraceQuery setSpanName(String spanName) {
        this.spanName = spanName;
        return this;
    }

    public TraceQuery setSpanType(SpanData.SpanType spanType) {
        this.spanType = spanType;
        return this;
    }

    public TraceQuery setSpanStatus(SpanData.SpanStatus spanStatus) {
        this.spanStatus = spanStatus;
        return this;
    }

    public TraceQuery setStartTimeFrom(Instant startTimeFrom) {
        this.startTimeFrom = startTimeFrom;
        return this;
    }

    public TraceQuery setStartTimeTo(Instant startTimeTo) {
        this.startTimeTo = startTimeTo;
        return this;
    }

    public TraceQuery setEndTimeFrom(Instant endTimeFrom) {
        this.endTimeFrom = endTimeFrom;
        return this;
    }

    public TraceQuery setEndTimeTo(Instant endTimeTo) {
        this.endTimeTo = endTimeTo;
        return this;
    }

    public TraceQuery setMinDurationMs(Long minDurationMs) {
        this.minDurationMs = minDurationMs;
        return this;
    }

    public TraceQuery setMaxDurationMs(Long maxDurationMs) {
        this.maxDurationMs = maxDurationMs;
        return this;
    }

    public TraceQuery setTraceStatus(TraceData.TraceStatus traceStatus) {
        this.traceStatus = traceStatus;
        return this;
    }

    public TraceQuery addAttributeFilter(String key, Object value) {
        attributeFilters.put(key, value);
        return this;
    }

    public TraceQuery setLimit(Integer limit) {
        this.limit = limit;
        return this;
    }

    public TraceQuery setOffset(Integer offset) {
        this.offset = offset;
        return this;
    }

    public TraceQuery setSortBy(String sortBy) {
        this.sortBy = sortBy;
        return this;
    }

    public TraceQuery setSortDesc(boolean sortDesc) {
        this.sortDesc = sortDesc;
        return this;
    }

    // Getters

    public String getTraceId() {
        return traceId;
    }

    public String getAgentId() {
        return agentId;
    }

    public String getSessionId() {
        return sessionId;
    }

    public String getTaskId() {
        return taskId;
    }

    public String getSpanName() {
        return spanName;
    }

    public SpanData.SpanType getSpanType() {
        return spanType;
    }

    public SpanData.SpanStatus getSpanStatus() {
        return spanStatus;
    }

    public Instant getStartTimeFrom() {
        return startTimeFrom;
    }

    public Instant getStartTimeTo() {
        return startTimeTo;
    }

    public Instant getEndTimeFrom() {
        return endTimeFrom;
    }

    public Instant getEndTimeTo() {
        return endTimeTo;
    }

    public Long getMinDurationMs() {
        return minDurationMs;
    }

    public Long getMaxDurationMs() {
        return maxDurationMs;
    }

    public TraceData.TraceStatus getTraceStatus() {
        return traceStatus;
    }

    public Map<String, Object> getAttributeFilters() {
        return new HashMap<>(attributeFilters);
    }

    public Integer getLimit() {
        return limit;
    }

    public Integer getOffset() {
        return offset;
    }

    public String getSortBy() {
        return sortBy;
    }

    public boolean isSortDesc() {
        return sortDesc;
    }

    /**
     * 是否有任何过滤条件
     *
     * @return 是否有过滤条件
     */
    public boolean hasFilters() {
        return traceId != null
                || agentId != null
                || sessionId != null
                || taskId != null
                || spanName != null
                || spanType != null
                || spanStatus != null
                || startTimeFrom != null
                || startTimeTo != null
                || endTimeFrom != null
                || endTimeTo != null
                || minDurationMs != null
                || maxDurationMs != null
                || traceStatus != null
                || !attributeFilters.isEmpty();
    }

    @Override
    public String toString() {
        return String.format("TraceQuery{traceId='%s', agentId='%s', sessionId='%s', limit=%d}",
                traceId, agentId, sessionId, limit);
    }
}
