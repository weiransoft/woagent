package com.weiransoft.woagent.core.security.tools;

import java.time.Instant;

/**
 * 审批请求实体
 * 用于记录和管理工具执行的审批请求
 */
public class ApprovalRequest {
    
    /**
     * 审批请求 ID
     */
    private String id;
    
    /**
     * 工具名称
     */
    private String toolName;
    
    /**
     * 用户 ID
     */
    private String userId;
    
    /**
     * 请求原因
     */
    private String reason;
    
    /**
     * 风险等级
     */
    private RiskLevel riskLevel;
    
    /**
     * 审批状态：PENDING, APPROVED, REJECTED
     */
    private String status;
    
    /**
     * 审批人 ID
     */
    private String approverId;
    
    /**
     * 审批意见
     */
    private String approvalComment;
    
    /**
     * 创建时间
     */
    private Instant createdAt;
    
    /**
     * 审批时间
     */
    private Instant approvedAt;

    /**
     * 默认构造函数
     */
    public ApprovalRequest() {
    }

    /**
     * 构造方法
     * 
     * @param toolName 工具名称
     * @param userId 用户 ID
     * @param reason 请求原因
     * @param riskLevel 风险等级
     */
    public ApprovalRequest(String toolName, String userId, String reason, RiskLevel riskLevel) {
        this.id = java.util.UUID.randomUUID().toString();
        this.toolName = toolName;
        this.userId = userId;
        this.reason = reason;
        this.riskLevel = riskLevel;
        this.status = "PENDING";
        this.createdAt = Instant.now();
        this.approverId = null;
        this.approvalComment = null;
        this.approvedAt = null;
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getToolName() {
        return toolName;
    }

    public void setToolName(String toolName) {
        this.toolName = toolName;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }

    public RiskLevel getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(RiskLevel riskLevel) {
        this.riskLevel = riskLevel;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getApproverId() {
        return approverId;
    }

    public void setApproverId(String approverId) {
        this.approverId = approverId;
    }

    public String getApprovalComment() {
        return approvalComment;
    }

    public void setApprovalComment(String approvalComment) {
        this.approvalComment = approvalComment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(Instant approvedAt) {
        this.approvedAt = approvedAt;
    }

    /**
     * 批准请求
     * 
     * @param approverId 审批人 ID
     * @param comment 审批意见
     */
    public void approve(String approverId, String comment) {
        this.status = "APPROVED";
        this.approverId = approverId;
        this.approvalComment = comment;
        this.approvedAt = Instant.now();
    }

    /**
     * 拒绝请求
     * 
     * @param approverId 审批人 ID
     * @param comment 拒绝原因
     */
    public void reject(String approverId, String comment) {
        this.status = "REJECTED";
        this.approverId = approverId;
        this.approvalComment = comment;
        this.approvedAt = Instant.now();
    }

    /**
     * 检查是否已批准
     * 
     * @return 是否已批准
     */
    public boolean isApproved() {
        return "APPROVED".equals(status);
    }

    /**
     * 检查是否待审批
     * 
     * @return 是否待审批
     */
    public boolean isPending() {
        return "PENDING".equals(status);
    }

    @Override
    public String toString() {
        return "ApprovalRequest{" +
                "id='" + id + '\'' +
                ", toolName='" + toolName + '\'' +
                ", userId='" + userId + '\'' +
                ", status='" + status + '\'' +
                ", riskLevel=" + riskLevel +
                '}';
    }
}
