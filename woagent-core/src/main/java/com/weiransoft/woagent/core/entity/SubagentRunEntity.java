package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 子代理运行实体
 * 存储子代理的执行状态和结果
 * 
 * 用于：
 * - 跟踪代理执行状态
 * - 存储执行结果
 * - 支持任务方向调整
 */
@Entity
@Table(name = "subagent_runs", indexes = {
    @Index(name = "idx_runs_parent", columnList = "parent_id"),
    @Index(name = "idx_runs_status", columnList = "status"),
    @Index(name = "idx_runs_agent", columnList = "agent_name"),
    @Index(name = "idx_runs_owner", columnList = "owner"),
    @Index(name = "idx_runs_created", columnList = "created_at"),
    @Index(name = "idx_runs_heartbeat", columnList = "heartbeat")
})
public class SubagentRunEntity {

    /**
     * 运行 ID（主键）
     */
    @Id
    @Column(name = "run_id", length = 36)
    private String runId;

    /**
     * 代理名称
     */
    @Column(name = "agent_name", length = 200, nullable = false)
    private String agentName;

    /**
     * 任务描述
     */
    @Column(name = "task", columnDefinition = "TEXT", nullable = false)
    private String task;

    /**
     * 父运行 ID
     */
    @Column(name = "parent_id", length = 36)
    private String parentId;

    /**
     * 所有者
     */
    @Column(name = "owner", length = 36)
    private String owner;

    /**
     * 执行状态
     * PENDING, RUNNING, COMPLETED, FAILED, CANCELLED
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "PENDING";

    /**
     * 执行输出
     */
    @Column(name = "output", columnDefinition = "TEXT")
    private String output;

    /**
     * 错误信息
     */
    @Column(name = "error", columnDefinition = "TEXT")
    private String error;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * 开始时间
     */
    @Column(name = "started_at")
    private Instant startedAt;

    /**
     * 完成时间
     */
    @Column(name = "completed_at")
    private Instant completedAt;

    /**
     * 心跳时间
     */
    @Column(name = "heartbeat")
    private Instant heartbeat;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * 元数据（JSON 格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    /**
     * 调整消息（JSON 格式）
     */
    @Column(name = "steer_messages", columnDefinition = "TEXT")
    private String steerMessages;

    /**
     * 子运行 ID 列表（JSON 数组）
     */
    @Column(name = "children", columnDefinition = "TEXT")
    private String children;

    /**
     * 工作空间 ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

    /**
     * 默认构造方法
     */
    public SubagentRunEntity() {
        this.status = "PENDING";
    }

    /**
     * 创建运行实体
     * 
     * @param runId 运行 ID
     * @param agentName 代理名称
     * @param task 任务描述
     * @return 运行实体
     */
    public static SubagentRunEntity create(String runId, String agentName, String task) {
        SubagentRunEntity entity = new SubagentRunEntity();
        entity.setRunId(runId);
        entity.setAgentName(agentName);
        entity.setTask(task);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        return entity;
    }

    /**
     * 启动执行
     */
    public void start() {
        this.status = "RUNNING";
        this.startedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 完成执行
     * 
     * @param output 输出
     */
    public void complete(String output) {
        this.status = "COMPLETED";
        this.output = output;
        this.completedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 执行失败
     * 
     * @param error 错误信息
     */
    public void fail(String error) {
        this.status = "FAILED";
        this.error = error;
        this.completedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 取消执行
     */
    public void cancel() {
        this.status = "CANCELLED";
        this.completedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 更新心跳
     */
    public void updateHeartbeat() {
        this.heartbeat = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 检查是否为终态
     * 
     * @return 是否为终态
     */
    public boolean isTerminal() {
        return "COMPLETED".equals(status) || "FAILED".equals(status) || "CANCELLED".equals(status);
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

    public String getRunId() {
        return runId;
    }

    public void setRunId(String runId) {
        this.runId = runId;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getTask() {
        return task;
    }

    public void setTask(String task) {
        this.task = task;
    }

    public String getParentId() {
        return parentId;
    }

    public void setParentId(String parentId) {
        this.parentId = parentId;
    }

    public String getOwner() {
        return owner;
    }

    public void setOwner(String owner) {
        this.owner = owner;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getOutput() {
        return output;
    }

    public void setOutput(String output) {
        this.output = output;
    }

    public String getError() {
        return error;
    }

    public void setError(String error) {
        this.error = error;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Instant getHeartbeat() {
        return heartbeat;
    }

    public void setHeartbeat(Instant heartbeat) {
        this.heartbeat = heartbeat;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    public String getSteerMessages() {
        return steerMessages;
    }

    public void setSteerMessages(String steerMessages) {
        this.steerMessages = steerMessages;
    }

    public String getChildren() {
        return children;
    }

    public void setChildren(String children) {
        this.children = children;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
    }
}
