package com.weiransoft.woagent.business.observability.analysis.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 审批请求实体
 * 用于存储优化建议的审批请求信息
 */
@Entity
@Table(name = "analysis_approval_request")
public class ApprovalRequestEntity {
    
    /**
     * 审批请求 ID
     */
    @Id
    @Column(name = "approval_request_id", length = 64)
    private String approvalRequestId;
    
    /**
     * 分析报告 ID
     */
    @Column(name = "report_id", length = 64, nullable = false)
    private String reportId;
    
    /**
     * 提交人 ID
     */
    @Column(name = "submitter_id", length = 64, nullable = false)
    private String submitterId;
    
    /**
     * 审批人 ID
     */
    @Column(name = "approver_id", length = 64)
    private String approverId;
    
    /**
     * 审批状态：PENDING, APPROVED, REJECTED
     */
    @Column(name = "status", length = 32, nullable = false)
    private String status;
    
    /**
     * 提交时间
     */
    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt;
    
    /**
     * 审批时间
     */
    @Column(name = "approved_at")
    private Instant approvedAt;
    
    /**
     * 审批意见
     */
    @Column(name = "comments", columnDefinition = "TEXT")
    private String comments;
    
    /**
     * 拒绝原因
     */
    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;
    
    // Getters and Setters
    
    public String getApprovalRequestId() {
        return approvalRequestId;
    }
    
    public void setApprovalRequestId(String approvalRequestId) {
        this.approvalRequestId = approvalRequestId;
    }
    
    public String getReportId() {
        return reportId;
    }
    
    public void setReportId(String reportId) {
        this.reportId = reportId;
    }
    
    public String getSubmitterId() {
        return submitterId;
    }
    
    public void setSubmitterId(String submitterId) {
        this.submitterId = submitterId;
    }
    
    public String getApproverId() {
        return approverId;
    }
    
    public void setApproverId(String approverId) {
        this.approverId = approverId;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public Instant getSubmittedAt() {
        return submittedAt;
    }
    
    public void setSubmittedAt(Instant submittedAt) {
        this.submittedAt = submittedAt;
    }
    
    public Instant getApprovedAt() {
        return approvedAt;
    }
    
    public void setApprovedAt(Instant approvedAt) {
        this.approvedAt = approvedAt;
    }
    
    public String getComments() {
        return comments;
    }
    
    public void setComments(String comments) {
        this.comments = comments;
    }
    
    public String getRejectionReason() {
        return rejectionReason;
    }
    
    public void setRejectionReason(String rejectionReason) {
        this.rejectionReason = rejectionReason;
    }
}
