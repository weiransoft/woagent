package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Swarm 事件实体
 * 存储 Swarm 模块的事件追踪记录
 * 
 * 用于：
 * - 事件追踪
 * - 状态变更记录
 * - 审计日志
 */
@Entity
@Table(name = "swarm_events", indexes = {
    @Index(name = "idx_events_run", columnList = "run_id"),
    @Index(name = "idx_events_kind", columnList = "kind"),
    @Index(name = "idx_events_timestamp", columnList = "timestamp")
})
public class SwarmEventEntity {

    /**
     * 事件 ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "event_id", length = 36)
    private String eventId;

    /**
     * 运行 ID
     */
    @Column(name = "run_id", length = 36, nullable = false)
    private String runId;

    /**
     * 事件类型
     * 如：RUN_STARTED, RUN_COMPLETED, PHASE_STARTED, TASK_ASSIGNED, etc.
     */
    @Column(name = "kind", length = 100, nullable = false)
    private String kind;

    /**
     * 事件数据（JSON 格式）
     */
    @Column(name = "payload", columnDefinition = "TEXT")
    private String payload;

    /**
     * 时间戳
     */
    @Column(name = "timestamp", nullable = false)
    private Instant timestamp;

    /**
     * 工作空间 ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 智能体 ID
     */
    @Column(name = "agent_id", length = 36)
    private String agentId;

    /**
     * 默认构造方法
     */
    public SwarmEventEntity() {
        this.timestamp = Instant.now();
    }

    /**
     * 创建事件实体
     * 
     * @param runId 运行 ID
     * @param kind 事件类型
     * @param payload 事件数据
     * @return 事件实体
     */
    public static SwarmEventEntity create(String runId, String kind, String payload) {
        SwarmEventEntity entity = new SwarmEventEntity();
        entity.setRunId(runId);
        entity.setKind(kind);
        entity.setPayload(payload);
        entity.setTimestamp(Instant.now());
        return entity;
    }

    @PrePersist
    protected void onPersist() {
        if (timestamp == null) {
            timestamp = Instant.now();
        }
    }

    // Getters and Setters

    public String getEventId() {
        return eventId;
    }

    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    public String getRunId() {
        return runId;
    }

    public void setRunId(String runId) {
        this.runId = runId;
    }

    public String getKind() {
        return kind;
    }

    public void setKind(String kind) {
        this.kind = kind;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public void setTimestamp(Instant timestamp) {
        this.timestamp = timestamp;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }
}
