package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 规则执行实体
 * 存储规则执行的记录
 */
@Entity
@Table(name = "rule_executions", indexes = {
    @Index(name = "idx_rule_id", columnList = "rule_id"),
    @Index(name = "idx_execution_status", columnList = "execution_status"),
    @Index(name = "idx_execution_time", columnList = "execution_time")
})
public class RuleExecutionEntity {

    /**
     * 执行ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 规则ID
     */
    @Column(name = "rule_id", length = 36, nullable = false)
    private String ruleId;

    /**
     * 执行上下文（JSON格式）
     */
    @Column(name = "execution_context", columnDefinition = "TEXT")
    private String executionContext;

    /**
     * 执行结果（JSON格式）
     */
    @Column(name = "execution_result", columnDefinition = "TEXT")
    private String executionResult;

    /**
     * 执行状态
     */
    @Column(name = "execution_status", length = 50, nullable = false)
    private String executionStatus;

    /**
     * 执行时间
     */
    @Column(name = "execution_time", nullable = false)
    private Instant executionTime;

    /**
     * 执行时长（毫秒）
     */
    @Column(name = "execution_duration_ms")
    private Integer executionDurationMs;

    /**
     * 错误信息
     */
    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @PrePersist
    protected void onPersist() {
        if (executionTime == null) {
            executionTime = Instant.now();
        }
    }

    // Getters and Setters
    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRuleId() {
        return ruleId;
    }

    public void setRuleId(String ruleId) {
        this.ruleId = ruleId;
    }

    public String getExecutionContext() {
        return executionContext;
    }

    public void setExecutionContext(String executionContext) {
        this.executionContext = executionContext;
    }

    public String getExecutionResult() {
        return executionResult;
    }

    public void setExecutionResult(String executionResult) {
        this.executionResult = executionResult;
    }

    public String getExecutionStatus() {
        return executionStatus;
    }

    public void setExecutionStatus(String executionStatus) {
        this.executionStatus = executionStatus;
    }

    public Instant getExecutionTime() {
        return executionTime;
    }

    public void setExecutionTime(Instant executionTime) {
        this.executionTime = executionTime;
    }

    public Integer getExecutionDurationMs() {
        return executionDurationMs;
    }

    public void setExecutionDurationMs(Integer executionDurationMs) {
        this.executionDurationMs = executionDurationMs;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
