package com.weiransoft.woagent.core.observability.trace;

import java.io.Serializable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 跨度数据
 * 表示跟踪链路中的一个操作步骤
 */
public class SpanData implements Serializable {

    /**
     * 跨度 ID
     */
    private final String spanId;

    /**
     * 跟踪 ID
     */
    private final String traceId;

    /**
     * 父跨度 ID（可选）
     */
    private String parentSpanId;

    /**
     * 跨度名称
     */
    private final String name;

    /**
     * 开始时间
     */
    private Instant startTime;

    /**
     * 结束时间
     */
    private Instant endTime;

    /**
     * 跨度状态
     */
    private SpanStatus status;

    /**
     * 跨度类型
     */
    private SpanType type;

    /**
     * 跨度属性
     */
    private Map<String, Object> attributes;

    /**
     * 跨度事件
     */
    private List<SpanEvent> events;

    /**
     * 构造方法
     *
     * @param spanId 跨度 ID
     * @param traceId 跟踪 ID
     * @param name 跨度名称
     */
    public SpanData(String spanId, String traceId, String name) {
        this.spanId = spanId;
        this.traceId = traceId;
        this.name = name;
        this.startTime = Instant.now();
        this.status = SpanStatus.OK;
        this.type = SpanType.INTERNAL;
        this.attributes = new HashMap<>();
        this.events = new ArrayList<>();
    }

    /**
     * 跨度状态枚举
     */
    public enum SpanStatus {
        UNSET("未设置"),
        OK("成功"),
        ERROR("错误"),
        CANCELLED("已取消");

        private final String displayName;

        SpanStatus(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    /**
     * 跨度类型枚举
     */
    public enum SpanType {
        INTERNAL("内部"),
        LLM("LLM调用"),
        TOOL("工具调用"),
        AGENT("智能体"),
        SWARM("群组"),
        TASK("任务"),
        WORKFLOW("工作流"),
        EXTERNAL("外部调用");

        private final String displayName;

        SpanType(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() {
            return displayName;
        }
    }

    /**
     * 结束跨度
     *
     * @return 当前 SpanData 实例
     */
    public SpanData end() {
        this.endTime = Instant.now();
        return this;
    }

    /**
     * 设置结束时间
     *
     * @param endTime 结束时间
     * @return 当前 SpanData 实例
     */
    public SpanData setEndTime(Instant endTime) {
        this.endTime = endTime;
        return this;
    }

    /**
     * 设置开始时间
     *
     * @param startTime 开始时间
     * @return 当前 SpanData 实例
     */
    public SpanData setStartTime(Instant startTime) {
        this.startTime = startTime;
        return this;
    }

    /**
     * 设置父跨度 ID
     *
     * @param parentSpanId 父跨度 ID
     * @return 当前 SpanData 实例
     */
    public SpanData setParentSpanId(String parentSpanId) {
        this.parentSpanId = parentSpanId;
        return this;
    }

    /**
     * 设置跨度状态
     *
     * @param status 跨度状态
     * @return 当前 SpanData 实例
     */
    public SpanData setStatus(SpanStatus status) {
        this.status = status;
        return this;
    }

    /**
     * 设置跨度类型
     *
     * @param type 跨度类型
     * @return 当前 SpanData 实例
     */
    public SpanData setType(SpanType type) {
        this.type = type;
        return this;
    }

    /**
     * 设置跨度属性
     *
     * @param key 属性键
     * @param value 属性值
     * @return 当前 SpanData 实例
     */
    public SpanData setAttribute(String key, Object value) {
        attributes.put(key, value);
        return this;
    }

    /**
     * 添加跨度事件
     *
     * @param event 跨度事件
     * @return 当前 SpanData 实例
     */
    public SpanData addEvent(SpanEvent event) {
        events.add(event);
        return this;
    }

    /**
     * 添加错误事件
     *
     * @param message 错误消息
     * @param throwable 异常（可选）
     * @return 当前 SpanData 实例
     */
    public SpanData addErrorEvent(String message, Throwable throwable) {
        SpanEvent event = new SpanEvent("error", Instant.now())
                .setAttribute("message", message);
        if (throwable != null) {
            event.setAttribute("exception", throwable.getMessage());
            event.setAttribute("stack_trace", getStackTrace(throwable));
        }
        return addEvent(event);
    }

    /**
     * 获取堆栈跟踪
     *
     * @param throwable 异常
     * @return 堆栈跟踪字符串
     */
    private String getStackTrace(Throwable throwable) {
        java.io.StringWriter sw = new java.io.StringWriter();
        throwable.printStackTrace(new java.io.PrintWriter(sw));
        return sw.toString();
    }

    // Getters

    public String getSpanId() {
        return spanId;
    }

    public String getTraceId() {
        return traceId;
    }

    public String getParentSpanId() {
        return parentSpanId;
    }

    public String getName() {
        return name;
    }

    public Instant getStartTime() {
        return startTime;
    }

    public Instant getEndTime() {
        return endTime;
    }

    public SpanStatus getStatus() {
        return status;
    }

    public SpanType getType() {
        return type;
    }

    public Map<String, Object> getAttributes() {
        return new HashMap<>(attributes);
    }

    public List<SpanEvent> getEvents() {
        return new ArrayList<>(events);
    }

    /**
     * 获取跨度持续时间（毫秒）
     *
     * @return 持续时间（毫秒），如果结束时间未设置则返回 null
     */
    public Long getDurationMs() {
        if (endTime != null) {
            return java.time.Duration.between(startTime, endTime).toMillis();
        }
        return null;
    }

    @Override
    public String toString() {
        return String.format("SpanData{spanId='%s', name='%s', type=%s, status=%s, duration=%dms}",
                spanId, name, type, status, getDurationMs());
    }
}
