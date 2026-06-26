package com.weiransoft.woagent.business.swarm.workflow;

import java.time.Instant;
import java.util.List;

/**
 * 工作流状态报告类
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class WorkflowStatusReport {
    private String workflowId;
    private String name;
    private String description;
    private Workflow.WorkflowStatus status;
    private double progress;
    private int currentPhaseIndex;
    private Instant createdAt;
    private Instant startedAt;
    private Instant completedAt;
    private long durationMs;
    private List<PhaseStatusInfo> phases;

    /**
     * 获取工作流 ID
     * @return 工作流 ID
     */
    public String getWorkflowId() {
        return workflowId;
    }

    /**
     * 设置工作流 ID
     * @param workflowId 工作流 ID
     */
    public void setWorkflowId(String workflowId) {
        this.workflowId = workflowId;
    }

    /**
     * 获取名称
     * @return 名称
     */
    public String getName() {
        return name;
    }

    /**
     * 设置名称
     * @param name 名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 获取描述
     * @return 描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置描述
     * @param description 描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取状态
     * @return 状态
     */
    public Workflow.WorkflowStatus getStatus() {
        return status;
    }

    /**
     * 设置状态
     * @param status 状态
     */
    public void setStatus(Workflow.WorkflowStatus status) {
        this.status = status;
    }

    /**
     * 获取进度
     * @return 进度
     */
    public double getProgress() {
        return progress;
    }

    /**
     * 设置进度
     * @param progress 进度
     */
    public void setProgress(double progress) {
        this.progress = progress;
    }

    /**
     * 获取当前阶段索引
     * @return 当前阶段索引
     */
    public int getCurrentPhaseIndex() {
        return currentPhaseIndex;
    }

    /**
     * 设置当前阶段索引
     * @param currentPhaseIndex 当前阶段索引
     */
    public void setCurrentPhaseIndex(int currentPhaseIndex) {
        this.currentPhaseIndex = currentPhaseIndex;
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public Instant getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间
     * @param createdAt 创建时间
     */
    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 获取开始时间
     * @return 开始时间
     */
    public Instant getStartedAt() {
        return startedAt;
    }

    /**
     * 设置开始时间
     * @param startedAt 开始时间
     */
    public void setStartedAt(Instant startedAt) {
        this.startedAt = startedAt;
    }

    /**
     * 获取完成时间
     * @return 完成时间
     */
    public Instant getCompletedAt() {
        return completedAt;
    }

    /**
     * 设置完成时间
     * @param completedAt 完成时间
     */
    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    /**
     * 获取持续时间（毫秒）
     * @return 持续时间
     */
    public long getDurationMs() {
        return durationMs;
    }

    /**
     * 设置持续时间（毫秒）
     * @param durationMs 持续时间
     */
    public void setDurationMs(long durationMs) {
        this.durationMs = durationMs;
    }

    /**
     * 获取阶段列表
     * @return 阶段列表
     */
    public List<PhaseStatusInfo> getPhases() {
        return phases;
    }

    /**
     * 设置阶段列表
     * @param phases 阶段列表
     */
    public void setPhases(List<PhaseStatusInfo> phases) {
        this.phases = phases;
    }
}
