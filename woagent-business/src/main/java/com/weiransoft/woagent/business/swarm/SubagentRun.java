package com.weiransoft.woagent.business.swarm;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 子代理运行状态
 * 管理单个子代理的执行状态和结果
 * 
 * 根据智能代理集群模块 PRD，SubagentRun 用于：
 * - 跟踪代理执行状态
 * - 存储执行结果
 * - 支持任务方向调整
 */
public class SubagentRun {

    /**
     * 运行状态枚举
     */
    public enum RunStatus {
        PENDING("等待中", "代理已创建，等待执行"),
        RUNNING("运行中", "代理正在执行任务"),
        COMPLETED("已完成", "代理已完成任务"),
        FAILED("失败", "代理执行失败"),
        CANCELLED("已取消", "代理被取消执行");

        private final String displayName;
        private final String description;

        RunStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 运行 ID
     */
    private final String runId;

    /**
     * 代理名称
     */
    private final String agentName;

    /**
     * 任务描述
     */
    private final String task;

    /**
     * 父运行 ID（可选）
     */
    private final String parentId;

    /**
     * 当前状态 - 使用 volatile 保证多线程可见性
     * 修复 P2-10: 原状态字段没有 volatile 修饰，存在多线程可见性问题
     */
    private volatile RunStatus status;

    /**
     * 执行输出
     */
    private String output;

    /**
     * 错误信息
     */
    private String error;

    /**
     * 创建时间
     */
    private final Instant createdAt;

    /**
     * 开始时间
     */
    private Instant startedAt;

    /**
     * 完成时间
     */
    private Instant completedAt;

    /**
     * 元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 调整消息列表
     */
    private final Map<String, String> steerMessages;

    /**
     * 构造方法
     * 
     * @param agentName 代理名称
     * @param task 任务描述
     * @param parentId 父运行 ID（可选）
     */
    public SubagentRun(String agentName, String task, String parentId) {
        this.runId = UUID.randomUUID().toString();
        this.agentName = agentName;
        this.task = task;
        this.parentId = parentId;
        this.status = RunStatus.PENDING;
        this.createdAt = Instant.now();
        this.metadata = new ConcurrentHashMap<>();
        this.steerMessages = new ConcurrentHashMap<>();
    }

    /**
     * 创建子代理运行实例（静态工厂方法）
     * 
     * @param agentName 代理名称
     * @param task 任务描述
     * @return 子代理运行实例
     */
    public static SubagentRun create(String agentName, String task) {
        return new SubagentRun(agentName, task, null);
    }

    /**
     * 创建子代理运行实例（带父运行 ID）
     * 
     * @param agentName 代理名称
     * @param task 任务描述
     * @param parentId 父运行 ID
     * @return 子代理运行实例
     */
    public static SubagentRun create(String agentName, String task, String parentId) {
        return new SubagentRun(agentName, task, parentId);
    }

    /**
     * 启动执行
     * 
     * @return 是否成功启动
     */
    public boolean start() {
        if (status != RunStatus.PENDING) {
            return false;
        }
        this.status = RunStatus.RUNNING;
        this.startedAt = Instant.now();
        return true;
    }

    /**
     * 完成执行
     * 
     * @param output 执行输出
     */
    public void complete(String output) {
        this.status = RunStatus.COMPLETED;
        this.output = output;
        this.completedAt = Instant.now();
    }

    /**
     * 执行失败
     * 
     * @param error 错误信息
     */
    public void fail(String error) {
        this.status = RunStatus.FAILED;
        this.error = error;
        this.completedAt = Instant.now();
    }

    /**
     * 取消执行
     */
    public void cancel() {
        this.status = RunStatus.CANCELLED;
        this.completedAt = Instant.now();
    }

    /**
     * 添加调整消息
     * 
     * @param messageId 消息 ID
     * @param message 调整消息
     */
    public void addSteerMessage(String messageId, String message) {
        steerMessages.put(messageId, message);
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
     * 检查是否已完成（成功或失败）
     * 
     * @return 是否已完成
     */
    public boolean isFinished() {
        return status == RunStatus.COMPLETED || 
               status == RunStatus.FAILED || 
               status == RunStatus.CANCELLED;
    }

    /**
     * 获取执行时长（毫秒）
     * 
     * @return 执行时长，如果未完成返回 -1
     */
    public long getDurationMs() {
        if (startedAt == null) {
            return -1;
        }
        Instant end = completedAt != null ? completedAt : Instant.now();
        return end.toEpochMilli() - startedAt.toEpochMilli();
    }

    // Getters

    public String getRunId() {
        return runId;
    }

    public String getAgentName() {
        return agentName;
    }

    public String getTask() {
        return task;
    }

    public String getParentId() {
        return parentId;
    }

    public RunStatus getStatus() {
        return status;
    }

    public String getOutput() {
        return output;
    }

    public String getError() {
        return error;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public Map<String, String> getSteerMessages() {
        return steerMessages;
    }
}
