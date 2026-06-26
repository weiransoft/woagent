package com.weiransoft.woagent.business.swarm.planning;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * 生成的工作流
 * 表示动态生成的工作流
 */
public class GeneratedWorkflow {

    /**
     * 工作流 ID
     */
    private String workflowId;

    /**
     * 任务描述
     */
    private String taskDescription;

    /**
     * 工作流约束
     */
    private WorkflowConstraints constraints;

    /**
     * 任务复杂度
     */
    private TaskComplexity complexity;

    /**
     * 生成的阶段
     */
    private List<GeneratedPhase> phases;

    /**
     * 阶段依赖关系
     */
    private Map<String, List<String>> dependencies;

    /**
     * 估算总时长（毫秒）
     */
    private long estimatedTotalDurationMs;

    /**
     * 生成时间
     */
    private Instant generatedAt;

    public GeneratedWorkflow() {
        this.workflowId = java.util.UUID.randomUUID().toString();
        this.generatedAt = Instant.now();
    }

    // Getters and Setters
    public String getWorkflowId() { return workflowId; }
    public void setWorkflowId(String workflowId) { this.workflowId = workflowId; }
    public String getTaskDescription() { return taskDescription; }
    public void setTaskDescription(String taskDescription) { this.taskDescription = taskDescription; }
    public WorkflowConstraints getConstraints() { return constraints; }
    public void setConstraints(WorkflowConstraints constraints) { this.constraints = constraints; }
    public TaskComplexity getComplexity() { return complexity; }
    public void setComplexity(TaskComplexity complexity) { this.complexity = complexity; }
    public List<GeneratedPhase> getPhases() { return phases; }
    public void setPhases(List<GeneratedPhase> phases) { this.phases = phases; }
    public Map<String, List<String>> getDependencies() { return dependencies; }
    public void setDependencies(Map<String, List<String>> dependencies) { this.dependencies = dependencies; }
    public long getEstimatedTotalDurationMs() { return estimatedTotalDurationMs; }
    public void setEstimatedTotalDurationMs(long estimatedTotalDurationMs) { this.estimatedTotalDurationMs = estimatedTotalDurationMs; }
    public Instant getGeneratedAt() { return generatedAt; }
    public void setGeneratedAt(Instant generatedAt) { this.generatedAt = generatedAt; }
}
