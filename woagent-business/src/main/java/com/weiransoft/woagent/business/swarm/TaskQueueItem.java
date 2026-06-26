package com.weiransoft.woagent.business.swarm;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Map;

/**
 * 任务队列项
 * 表示任务队列中的一个任务
 * 
 * 根据智能代理集群模块 PRD，TaskQueueItem 用于：
 * - 管理待执行任务
 * - 支持优先级调度
 * - 跟踪任务状态
 */
public class TaskQueueItem {

    /**
     * 任务优先级枚举
     */
    public enum Priority {
        CRITICAL(5, "紧急", "最高优先级，需要立即处理"),
        HIGH(4, "高", "高优先级任务"),
        NORMAL(3, "普通", "普通优先级任务"),
        LOW(2, "低", "低优先级任务"),
        BACKGROUND(1, "后台", "后台任务，空闲时处理");

        private final int level;
        private final String displayName;
        private final String description;

        Priority(int level, String displayName, String description) {
            this.level = level;
            this.displayName = displayName;
            this.description = description;
        }

        public int getLevel() {
            return level;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 任务状态枚举
     */
    public enum TaskStatus {
        QUEUED("排队中", "任务已加入队列"),
        ASSIGNED("已分配", "任务已分配给代理"),
        RUNNING("运行中", "任务正在执行"),
        COMPLETED("已完成", "任务已完成"),
        FAILED("失败", "任务执行失败"),
        CANCELLED("已取消", "任务已取消");

        private final String displayName;
        private final String description;

        TaskStatus(String displayName, String description) {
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
     * 任务 ID
     */
    private final String taskId;

    /**
     * 任务名称
     */
    private final String name;

    /**
     * 任务描述
     */
    private final String description;

    /**
     * 任务类型
     */
    private final String taskType;

    /**
     * 优先级
     */
    private final Priority priority;

    /**
     * 当前状态
     */
    private TaskStatus status;

    /**
     * 分配的代理 ID
     */
    private String assignedAgentId;

    /**
     * 关联的运行 ID
     */
    private String runId;

    /**
     * 任务参数
     */
    private final Map<String, Object> parameters;

    /**
     * 执行结果
     */
    private Object result;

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
     * 截止时间
     */
    private Instant deadline;

    /**
     * 重试次数
     */
    private int retryCount;

    /**
     * 最大重试次数
     */
    private final int maxRetries;

    /**
     * 构造方法
     * 
     * @param name 任务名称
     * @param description 任务描述
     * @param taskType 任务类型
     * @param priority 优先级
     */
    public TaskQueueItem(String name, String description, String taskType, Priority priority) {
        this.taskId = UUID.randomUUID().toString();
        this.name = name;
        this.description = description;
        this.taskType = taskType;
        this.priority = priority != null ? priority : Priority.NORMAL;
        this.status = TaskStatus.QUEUED;
        this.parameters = new ConcurrentHashMap<>();
        this.createdAt = Instant.now();
        this.maxRetries = 3;
        this.retryCount = 0;
    }

    /**
     * 创建任务项（静态工厂方法）
     * 
     * @param name 任务名称
     * @param description 任务描述
     * @param taskType 任务类型
     * @return 任务项实例
     */
    public static TaskQueueItem create(String name, String description, String taskType) {
        return new TaskQueueItem(name, description, taskType, Priority.NORMAL);
    }

    /**
     * 创建高优先级任务项
     * 
     * @param name 任务名称
     * @param description 任务描述
     * @param taskType 任务类型
     * @return 任务项实例
     */
    public static TaskQueueItem createHighPriority(String name, String description, String taskType) {
        return new TaskQueueItem(name, description, taskType, Priority.HIGH);
    }

    /**
     * 分配给代理
     * 
     * @param agentId 代理 ID
     * @param runId 运行 ID
     */
    public void assign(String agentId, String runId) {
        this.assignedAgentId = agentId;
        this.runId = runId;
        this.status = TaskStatus.ASSIGNED;
    }

    /**
     * 开始执行
     */
    public void start() {
        this.status = TaskStatus.RUNNING;
        this.startedAt = Instant.now();
    }

    /**
     * 完成执行
     * 
     * @param result 执行结果
     */
    public void complete(Object result) {
        this.status = TaskStatus.COMPLETED;
        this.result = result;
        this.completedAt = Instant.now();
    }

    /**
     * 执行失败
     * 
     * @param error 错误信息
     * @return 是否可以重试
     */
    public boolean fail(String error) {
        this.error = error;
        this.retryCount++;
        
        if (retryCount < maxRetries) {
            this.status = TaskStatus.QUEUED;
            this.assignedAgentId = null;
            this.runId = null;
            return true;
        } else {
            this.status = TaskStatus.FAILED;
            this.completedAt = Instant.now();
            return false;
        }
    }

    /**
     * 取消任务
     */
    public void cancel() {
        this.status = TaskStatus.CANCELLED;
        this.completedAt = Instant.now();
    }

    /**
     * 设置参数
     * 
     * @param key 键
     * @param value 值
     */
    public void setParameter(String key, Object value) {
        parameters.put(key, value);
    }

    /**
     * 获取参数
     * 
     * @param key 键
     * @return 值
     */
    public Object getParameter(String key) {
        return parameters.get(key);
    }

    /**
     * 设置截止时间
     * 
     * @param deadline 截止时间
     */
    public void setDeadline(Instant deadline) {
        this.deadline = deadline;
    }

    /**
     * 检查是否超时
     * 
     * @return 是否超时
     */
    public boolean isOverdue() {
        return deadline != null && Instant.now().isAfter(deadline);
    }

    /**
     * 检查是否已完成
     * 
     * @return 是否已完成
     */
    public boolean isFinished() {
        return status == TaskStatus.COMPLETED || 
               status == TaskStatus.FAILED || 
               status == TaskStatus.CANCELLED;
    }

    /**
     * 获取执行时长（毫秒）
     * 
     * @return 执行时长，如果未开始返回 -1
     */
    public long getDurationMs() {
        if (startedAt == null) {
            return -1;
        }
        Instant end = completedAt != null ? completedAt : Instant.now();
        return end.toEpochMilli() - startedAt.toEpochMilli();
    }

    // Getters

    public String getTaskId() {
        return taskId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getTaskType() {
        return taskType;
    }

    public Priority getPriority() {
        return priority;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public String getAssignedAgentId() {
        return assignedAgentId;
    }

    public String getRunId() {
        return runId;
    }

    public Map<String, Object> getParameters() {
        return parameters;
    }

    public Object getResult() {
        return result;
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

    public Instant getDeadline() {
        return deadline;
    }

    public int getRetryCount() {
        return retryCount;
    }

    public int getMaxRetries() {
        return maxRetries;
    }
}
