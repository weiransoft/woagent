package com.weiransoft.woagent.business.swarm.store;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Swarm 事件
 * 表示 Swarm 模块中的事件
 */
public class SwarmEvent {

    /**
     * 事件 ID
     */
    private final String eventId;

    /**
     * 运行 ID
     */
    private final String runId;

    /**
     * 事件类型
     */
    private final String kind;

    /**
     * 事件数据
     */
    private final Map<String, Object> payload;

    /**
     * 时间戳
     */
    private final Instant timestamp;

    /**
     * 构造方法
     * 
     * @param runId 运行 ID
     * @param kind 事件类型
     * @param payload 事件数据
     */
    public SwarmEvent(String runId, String kind, Map<String, Object> payload) {
        this.eventId = UUID.randomUUID().toString();
        this.runId = runId;
        this.kind = kind;
        this.payload = payload;
        this.timestamp = Instant.now();
    }

    /**
     * 构造方法
     * 
     * @param eventId 事件 ID
     * @param runId 运行 ID
     * @param kind 事件类型
     * @param payload 事件数据
     * @param timestamp 时间戳
     */
    public SwarmEvent(String eventId, String runId, String kind, 
                      Map<String, Object> payload, Instant timestamp) {
        this.eventId = eventId;
        this.runId = runId;
        this.kind = kind;
        this.payload = payload;
        this.timestamp = timestamp;
    }

    /**
     * 创建事件
     * 
     * @param runId 运行 ID
     * @param kind 事件类型
     * @param payload 事件数据
     * @return 事件实例
     */
    public static SwarmEvent create(String runId, String kind, Map<String, Object> payload) {
        return new SwarmEvent(runId, kind, payload);
    }

    // Getters

    public String getEventId() {
        return eventId;
    }

    public String getRunId() {
        return runId;
    }

    public String getKind() {
        return kind;
    }

    public Map<String, Object> getPayload() {
        return payload;
    }

    public Instant getTimestamp() {
        return timestamp;
    }
}
