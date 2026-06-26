package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 工作流执行记录实体
 * 存储工作流的执行历史和详细记录
 * 
 * 用于：
 * - 执行历史追踪
 * - 性能分析
 * - 问题排查
 * - 统计报表
 */
@Entity
@Table(name = "workflow_executions", indexes = {
    @Index(name = "idx_wf_exec_workflow", columnList = "workflow_id"),
    @Index(name = "idx_wf_exec_status", columnList = "status"),
    @Index(name = "idx_wf_exec_phase", columnList = "phase_id"),
    @Index(name = "idx_wf_exec_agent", columnList = "agent_id"),
    @Index(name = "idx_wf_exec_started", columnList = "started_at"),
    @Index(name = "idx_wf_exec_completed", columnList = "completed_at")
})
public class WorkflowExecutionEntity {

    /**
     * 执行记录 ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "execution_id", length = 36)
    private String executionId;

    /**
     * 工作流 ID
     */
    @Column(name = "workflow_id", length = 36, nullable = false)
    private String workflowId;

    /**
     * 阶段 ID
     */
    @Column(name = "phase_id", length = 36)
    private String phaseId;

    /**
     * 阶段名称
     */
    @Column(name = "phase_name", length = 200)
    private String phaseName;

    /**
     * 任务 ID
     */
    @Column(name = "task_id", length = 36)
    private String taskId;

    /**
     * 任务名称
     */
    @Column(name = "task_name", length = 200)
    private String taskName;

    /**
     * 执行智能体 ID
     */
    @Column(name = "agent_id", length = 36)
    private String agentId;

    /**
     * 执行智能体名称
     */
    @Column(name = "agent_name", length = 200)
    private String agentName;

    /**
     * 执行状态
     * PENDING, RUNNING, COMPLETED, FAILED, CANCELLED, SKIPPED
     */
    @Column(name = "status", length = 20, nullable = false)
    private String status = "PENDING";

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
     * 执行时长（毫秒）
     */
    @Column(name = "duration_ms")
    private Long durationMs;

    /**
     * 输入数据（JSON 格式）
     */
    @Column(name = "input_data", columnDefinition = "TEXT")
    private String inputData;

    /**
     * 输出数据（JSON 格式）
     */
    @Column(name = "output_data", columnDefinition = "TEXT")
    private String outputData;

    /**
     * 错误信息
     */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    /**
     * 错误堆栈
     */
    @Column(name = "error_stack_trace", columnDefinition = "TEXT")
    private String errorStackTrace;

    /**
     * 重试次数
     */
    @Column(name = "retry_count")
    private Integer retryCount = 0;

    /**
     * 最大重试次数
     */
    @Column(name = "max_retries")
    private Integer maxRetries = 3;

    /**
     * 工作空间 ID
     */
    @Column(name = "workspace_id", length = 36)
    private String workspaceId;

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
     * 元数据（JSON 格式）
     */
    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadata;

    /**
     * 父执行 ID（用于子任务）
     */
    @Column(name = "parent_execution_id", length = 36)
    private String parentExecutionId;

    /**
     * 执行顺序
     */
    @Column(name = "execution_order")
    private Integer executionOrder;

    /**
     * 是否并行执行
     */
    @Column(name = "parallel_execution")
    private Boolean parallelExecution = false;

    /**
     * Token 使用量
     */
    @Column(name = "token_usage")
    private Long tokenUsage;

    /**
     * 默认构造方法
     */
    public WorkflowExecutionEntity() {
        this.status = "PENDING";
        this.retryCount = 0;
        this.maxRetries = 3;
        this.parallelExecution = false;
    }

    /**
     * 创建执行记录
     * 
     * @param workflowId 工作流 ID
     * @param phaseId 阶段 ID
     * @param taskId 任务 ID
     * @return 执行记录实体
     */
    public static WorkflowExecutionEntity create(String workflowId, String phaseId, String taskId) {
        WorkflowExecutionEntity entity = new WorkflowExecutionEntity();
        entity.setWorkflowId(workflowId);
        entity.setPhaseId(phaseId);
        entity.setTaskId(taskId);
        entity.setCreatedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
        return entity;
    }

    /**
     * 开始执行
     */
    public void start() {
        this.status = "RUNNING";
        this.startedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 完成执行
     * 
     * @param output 输出数据
     */
    public void complete(String output) {
        this.status = "COMPLETED";
        this.outputData = output;
        this.completedAt = Instant.now();
        if (startedAt != null) {
            this.durationMs = completedAt.toEpochMilli() - startedAt.toEpochMilli();
        }
        this.updatedAt = Instant.now();
    }

    /**
     * 执行失败
     * 
     * @param error 错误信息
     * @param stackTrace 错误堆栈
     */
    public void fail(String error, String stackTrace) {
        this.status = "FAILED";
        this.errorMessage = error;
        this.errorStackTrace = stackTrace;
        this.completedAt = Instant.now();
        if (startedAt != null) {
            this.durationMs = completedAt.toEpochMilli() - startedAt.toEpochMilli();
        }
        this.updatedAt = Instant.now();
    }

    /**
     * 取消执行
     */
    public void cancel() {
        this.status = "CANCELLED";
        this.completedAt = Instant.now();
        if (startedAt != null) {
            this.durationMs = completedAt.toEpochMilli() - startedAt.toEpochMilli();
        }
        this.updatedAt = Instant.now();
    }

    /**
     * 跳过执行
     * 
     * @param reason 跳过原因
     */
    public void skip(String reason) {
        this.status = "SKIPPED";
        this.errorMessage = reason;
        this.completedAt = Instant.now();
        this.updatedAt = Instant.now();
    }

    /**
     * 增加重试次数
     * 
     * @return 是否可以继续重试
     */
    public boolean incrementRetry() {
        this.retryCount++;
        this.updatedAt = Instant.now();
        return this.retryCount < this.maxRetries;
    }

    /**
     * 检查是否可以重试
     * 
     * @return 是否可以重试
     */
    public boolean canRetry() {
        return this.retryCount < this.maxRetries;
    }

    /**
     * 检查是否为终态
     * 
     * @return 是否为终态
     */
    public boolean isTerminal() {
        return "COMPLETED".equals(status) || "FAILED".equals(status) || 
               "CANCELLED".equals(status) || "SKIPPED".equals(status);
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

    public String getExecutionId() {
        return executionId;
    }

    public void setExecutionId(String executionId) {
        this.executionId = executionId;
    }

    public String getWorkflowId() {
        return workflowId;
    }

    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }

    public String getPhaseId() {
        return phaseId;
    }

    public void setPhaseId(String phaseId) {
        this.phaseId = phaseId;
    }

    public String getPhaseName() {
        return phaseName;
    }

    public void setPhaseName(String phaseName) {
        this.phaseName = phaseName;
    }

    public String getTaskId() {
        return taskId;
    }

    public void setTaskId(String taskId) {
        this.taskId = taskId;
    }

    public String getTaskName() {
        return taskName;
    }

    public void setTaskName(String taskName) {
        this.taskName = taskName;
    }

    public String getAgentId() {
        return agentId;
    }

    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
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

    public Long getDurationMs() {
        return durationMs;
    }

    public void setDurationMs(Long durationMs) {
        this.durationMs = durationMs;
    }

    public String getInputData() {
        return inputData;
    }

    public void setInputData(String inputData) {
        this.inputData = inputData;
    }

    public String getOutputData() {
        return outputData;
    }

    public void setOutputData(String outputData) {
        this.outputData = outputData;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }

    public String getErrorStackTrace() {
        return errorStackTrace;
    }

    public void setErrorStackTrace(String errorStackTrace) {
        this.errorStackTrace = errorStackTrace;
    }

    public Integer getRetryCount() {
        return retryCount;
    }

    public void setRetryCount(Integer retryCount) {
        this.retryCount = retryCount;
    }

    public Integer getMaxRetries() {
        return maxRetries;
    }

    public void setMaxRetries(Integer maxRetries) {
        this.maxRetries = maxRetries;
    }

    public String getWorkspaceId() {
        return workspaceId;
    }

    public void setWorkspaceId(String workspaceId) {
        this.workspaceId = workspaceId;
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

    public String getMetadata() {
        return metadata;
    }

    public void setMetadata(String metadata) {
        this.metadata = metadata;
    }

    public String getParentExecutionId() {
        return parentExecutionId;
    }

    public void setParentExecutionId(String parentExecutionId) {
        this.parentExecutionId = parentExecutionId;
    }

    public Integer getExecutionOrder() {
        return executionOrder;
    }

    public void setExecutionOrder(Integer executionOrder) {
        this.executionOrder = executionOrder;
    }

    public Boolean getParallelExecution() {
        return parallelExecution;
    }

    public void setParallelExecution(Boolean parallelExecution) {
        this.parallelExecution = parallelExecution;
    }

    public Long getTokenUsage() {
        return tokenUsage;
    }

    public void setTokenUsage(Long tokenUsage) {
        this.tokenUsage = tokenUsage;
    }
}
