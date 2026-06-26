package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 时钟事件实体
 * 存储定时任务和事件调度信息
 */
@Entity
@Table(name = "clock_events", indexes = {
    @Index(name = "idx_clock_status", columnList = "status"),
    @Index(name = "idx_clock_next_run", columnList = "next_run_at"),
    @Index(name = "idx_clock_workspace", columnList = "workspace_id")
})
public class ClockEvent {

    /**
     * 事件ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 工作空间ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 事件名称
     */
    @Column(name = "name", length = 200, nullable = false)
    private String name;

    /**
     * 事件类型：ONCE, REPEAT, CRON, DELAY
     */
    @Column(name = "event_type", length = 20, nullable = false)
    private String eventType;

    /**
     * Cron 表达式（用于 CRON 类型）
     */
    @Column(name = "cron_expression", length = 100)
    private String cronExpression;

    /**
     * 间隔时间（毫秒，用于 REPEAT 类型）
     */
    @Column(name = "interval_ms")
    private Long intervalMs;

    /**
     * 延迟时间（毫秒，用于 DELAY 类型）
     */
    @Column(name = "delay_ms")
    private Long delayMs;

    /**
     * 执行目标类型：AGENT, WORKFLOW, TASK, CALLBACK
     */
    @Column(name = "target_type", length = 20, nullable = false)
    private String targetType;

    /**
     * 执行目标ID
     */
    @Column(name = "target_id", length = 36)
    private String targetId;

    /**
     * 执行参数（JSON格式）
     */
    @Column(name = "parameters", columnDefinition = "TEXT")
    private String parameters;

    /**
     * 状态：PENDING, RUNNING, PAUSED, COMPLETED, FAILED
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "PENDING";

    /**
     * 下次执行时间
     */
    @Column(name = "next_run_at")
    private Instant nextRunAt;

    /**
     * 上次执行时间
     */
    @Column(name = "last_run_at")
    private Instant lastRunAt;

    /**
     * 执行次数
     */
    @Column(name = "run_count")
    private Integer runCount = 0;

    /**
     * 最大执行次数（0表示无限制）
     */
    @Column(name = "max_run_count")
    private Integer maxRunCount = 0;

    /**
     * 最后执行结果
     */
    @Column(name = "last_result", columnDefinition = "TEXT")
    private String lastResult;

    /**
     * 最后错误信息
     */
    @Column(name = "last_error", length = 1000)
    private String lastError;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * 创建一次性事件
     */
    public static ClockEvent createOnce(String name, String targetType, String targetId, Instant runAt) {
        ClockEvent event = new ClockEvent();
        event.setName(name);
        event.setEventType("ONCE");
        event.setTargetType(targetType);
        event.setTargetId(targetId);
        event.setNextRunAt(runAt);
        event.setCreatedAt(Instant.now());
        event.setUpdatedAt(Instant.now());
        return event;
    }

    /**
     * 创建重复事件
     */
    public static ClockEvent createRepeat(String name, String targetType, String targetId, 
                                          long intervalMs, Instant firstRunAt) {
        ClockEvent event = new ClockEvent();
        event.setName(name);
        event.setEventType("REPEAT");
        event.setTargetType(targetType);
        event.setTargetId(targetId);
        event.setIntervalMs(intervalMs);
        event.setNextRunAt(firstRunAt);
        event.setCreatedAt(Instant.now());
        event.setUpdatedAt(Instant.now());
        return event;
    }

    /**
     * 创建 Cron 事件
     */
    public static ClockEvent createCron(String name, String targetType, String targetId, 
                                        String cronExpression) {
        ClockEvent event = new ClockEvent();
        event.setName(name);
        event.setEventType("CRON");
        event.setTargetType(targetType);
        event.setTargetId(targetId);
        event.setCronExpression(cronExpression);
        event.setCreatedAt(Instant.now());
        event.setUpdatedAt(Instant.now());
        return event;
    }

    /**
     * 记录执行
     */
    public void recordExecution(boolean success, String result, String error) {
        this.lastRunAt = Instant.now();
        this.runCount = (this.runCount == null ? 0 : this.runCount) + 1;
        this.lastResult = result;
        this.lastError = success ? null : error;
        this.updatedAt = Instant.now();
    }

    /**
     * 计算下次执行时间
     */
    public void calculateNextRun() {
        if ("REPEAT".equals(eventType) && intervalMs != null) {
            this.nextRunAt = Instant.now().plusMillis(intervalMs);
        } else if ("ONCE".equals(eventType)) {
            this.status = "COMPLETED";
        }
        this.updatedAt = Instant.now();
    }

    @PrePersist
    protected void onPersist() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getCronExpression() {
        return cronExpression;
    }

    public void setCronExpression(String cronExpression) {
        this.cronExpression = cronExpression;
    }

    public Long getIntervalMs() {
        return intervalMs;
    }

    public void setIntervalMs(Long intervalMs) {
        this.intervalMs = intervalMs;
    }

    public Long getDelayMs() {
        return delayMs;
    }

    public void setDelayMs(Long delayMs) {
        this.delayMs = delayMs;
    }

    public String getTargetType() {
        return targetType;
    }

    public void setTargetType(String targetType) {
        this.targetType = targetType;
    }

    public String getTargetId() {
        return targetId;
    }

    public void setTargetId(String targetId) {
        this.targetId = targetId;
    }

    public String getParameters() {
        return parameters;
    }

    public void setParameters(String parameters) {
        this.parameters = parameters;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Instant getNextRunAt() {
        return nextRunAt;
    }

    public void setNextRunAt(Instant nextRunAt) {
        this.nextRunAt = nextRunAt;
    }

    public Instant getLastRunAt() {
        return lastRunAt;
    }

    public void setLastRunAt(Instant lastRunAt) {
        this.lastRunAt = lastRunAt;
    }

    public Integer getRunCount() {
        return runCount;
    }

    public void setRunCount(Integer runCount) {
        this.runCount = runCount;
    }

    public Integer getMaxRunCount() {
        return maxRunCount;
    }

    public void setMaxRunCount(Integer maxRunCount) {
        this.maxRunCount = maxRunCount;
    }

    public String getLastResult() {
        return lastResult;
    }

    public void setLastResult(String lastResult) {
        this.lastResult = lastResult;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
