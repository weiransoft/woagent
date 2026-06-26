package com.weiransoft.woagent.business.swarm.workflow;

/**
 * 阶段状态信息类
 * 
 * @author WoAgent Team
 * @version 2.0
 */
public class PhaseStatusInfo {
    private String phaseId;
    private String name;
    private WorkflowPhase.PhaseStatus status;
    private double taskProgress;
    private boolean requiresApproval;
    private WorkflowPhase.ApprovalStatus approvalStatus;

    /**
     * 获取阶段 ID
     * @return 阶段 ID
     */
    public String getPhaseId() {
        return phaseId;
    }

    /**
     * 设置阶段 ID
     * @param phaseId 阶段 ID
     */
    public void setPhaseId(String phaseId) {
        this.phaseId = phaseId;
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
     * 获取状态
     * @return 状态
     */
    public WorkflowPhase.PhaseStatus getStatus() {
        return status;
    }

    /**
     * 设置状态
     * @param status 状态
     */
    public void setStatus(WorkflowPhase.PhaseStatus status) {
        this.status = status;
    }

    /**
     * 获取任务进度
     * @return 任务进度
     */
    public double getTaskProgress() {
        return taskProgress;
    }

    /**
     * 设置任务进度
     * @param taskProgress 任务进度
     */
    public void setTaskProgress(double taskProgress) {
        this.taskProgress = taskProgress;
    }

    /**
     * 是否需要审批
     * @return 是否需要审批
     */
    public boolean isRequiresApproval() {
        return requiresApproval;
    }

    /**
     * 设置是否需要审批
     * @param requiresApproval 是否需要审批
     */
    public void setRequiresApproval(boolean requiresApproval) {
        this.requiresApproval = requiresApproval;
    }

    /**
     * 获取审批状态
     * @return 审批状态
     */
    public WorkflowPhase.ApprovalStatus getApprovalStatus() {
        return approvalStatus;
    }

    /**
     * 设置审批状态
     * @param approvalStatus 审批状态
     */
    public void setApprovalStatus(WorkflowPhase.ApprovalStatus approvalStatus) {
        this.approvalStatus = approvalStatus;
    }
}
