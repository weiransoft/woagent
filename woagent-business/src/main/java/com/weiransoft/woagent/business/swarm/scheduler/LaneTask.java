package com.weiransoft.woagent.business.swarm.scheduler;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 泳道任务
 * 泳道队列中的任务
 */
public class LaneTask {

    /**
     * 任务 ID
     */
    private final String taskId;

    /**
     * 泳道
     */
    private LaneQueue.Lane lane;

    /**
     * 优先级
     */
    private int priority;

    /**
     * 负载数据
     */
    private final Object payload;

    /**
     * 入队时间
     */
    private final Instant enqueuedAt;

    /**
     * 出队时间
     */
    private Instant dequeuedAt;

    /**
     * 元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 构造方法
     * 
     * @param taskId 任务 ID
     * @param lane 泳道
     * @param priority 优先级
     * @param payload 负载
     */
    public LaneTask(String taskId, LaneQueue.Lane lane, int priority, Object payload) {
        this.taskId = taskId != null ? taskId : UUID.randomUUID().toString();
        this.lane = lane != null ? lane : LaneQueue.Lane.NORMAL;
        this.priority = priority;
        this.payload = payload;
        this.enqueuedAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
    }

    /**
     * 创建普通泳道任务
     * 
     * @param payload 负载
     * @return 任务实例
     */
    public static LaneTask normal(Object payload) {
        return new LaneTask(null, LaneQueue.Lane.NORMAL, 0, payload);
    }

    /**
     * 创建高优先级任务
     * 
     * @param payload 负载
     * @return 任务实例
     */
    public static LaneTask high(Object payload) {
        return new LaneTask(null, LaneQueue.Lane.HIGH, 1, payload);
    }

    /**
     * 创建紧急任务
     * 
     * @param payload 负载
     * @return 任务实例
     */
    public static LaneTask critical(Object payload) {
        return new LaneTask(null, LaneQueue.Lane.CRITICAL, 2, payload);
    }

    /**
     * 设置元数据
     * 
     * @param key 键
     * @param value 值
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
    }

    /**
     * 获取元数据
     * 
     * @param key 键
     * @return 值
     */
    public Object getMetadata(String key) {
        return metadata.get(key);
    }

    /**
     * 获取等待时间（毫秒）
     * 
     * @return 等待时间
     */
    public long getWaitTimeMs() {
        Instant end = dequeuedAt != null ? dequeuedAt : Instant.now();
        return end.toEpochMilli() - enqueuedAt.toEpochMilli();
    }

    // Getters and Setters

    public String getTaskId() {
        return taskId;
    }

    public LaneQueue.Lane getLane() {
        return lane;
    }

    public void setLane(LaneQueue.Lane lane) {
        this.lane = lane;
    }

    public int getPriority() {
        return priority;
    }

    public void setPriority(int priority) {
        this.priority = priority;
    }

    public Object getPayload() {
        return payload;
    }

    public Instant getEnqueuedAt() {
        return enqueuedAt;
    }

    public Instant getDequeuedAt() {
        return dequeuedAt;
    }

    public void setDequeuedAt(Instant dequeuedAt) {
        this.dequeuedAt = dequeuedAt;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }
}
