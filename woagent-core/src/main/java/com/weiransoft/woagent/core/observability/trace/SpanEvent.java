package com.weiransoft.woagent.core.observability.trace;

import java.io.Serializable;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * 跨度事件
 * 表示跨度内发生的具体事件
 */
public class SpanEvent implements Serializable {

    /**
     * 事件名称
     */
    private final String name;

    /**
     * 事件时间戳
     */
    private final Instant timestamp;

    /**
     * 事件属性
     */
    private Map<String, Object> attributes;

    /**
     * 构造方法
     *
     * @param name 事件名称
     * @param timestamp 事件时间戳
     */
    public SpanEvent(String name, Instant timestamp) {
        this.name = name;
        this.timestamp = timestamp;
        this.attributes = new HashMap<>();
    }

    /**
     * 创建当前时间的事件
     *
     * @param name 事件名称
     * @return 事件实例
     */
    public static SpanEvent now(String name) {
        return new SpanEvent(name, Instant.now());
    }

    /**
     * 设置事件属性
     *
     * @param key 属性键
     * @param value 属性值
     * @return 当前 SpanEvent 实例
     */
    public SpanEvent setAttribute(String key, Object value) {
        attributes.put(key, value);
        return this;
    }

    // Getters

    public String getName() {
        return name;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public Map<String, Object> getAttributes() {
        return new HashMap<>(attributes);
    }

    @Override
    public String toString() {
        return String.format("SpanEvent{name='%s', timestamp=%s}", name, timestamp);
    }
}
