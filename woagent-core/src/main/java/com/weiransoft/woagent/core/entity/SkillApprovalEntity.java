package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 技能审批实体类，对应数据库 skill_approvals 表
 * 使用 JPA 注解进行 ORM 映射
 */
@Entity
@Table(name = "skill_approvals")
public class SkillApprovalEntity {
    
    @Id
    @Column(length = 36)
    private String id;
    
    @Column(name = "skill_id", length = 100)
    private String skillId;
    
    @Column(name = "skill_name", length = 200)
    private String skillName;
    
    @Column(name = "requested_by", length = 100)
    private String requestedBy;
    
    @Column(name = "approver_id", length = 100)
    private String approverId;
    
    @Column(name = "risk_level", length = 20)
    private String riskLevel;
    
    @Column(name = "evaluation_details", columnDefinition = "TEXT")
    private String evaluationDetails;
    
    @Column(length = 20)
    private String status;
    
    @Column(name = "request_reason", columnDefinition = "TEXT")
    private String requestReason;
    
    @Column(name = "approval_comments", columnDefinition = "TEXT")
    private String approvalComments;
    
    @Column(name = "requested_at")
    private LocalDateTime requestedAt;
    
    @Column(name = "approved_at")
    private LocalDateTime approvedAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public SkillApprovalEntity() {
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getSkillId() {
        return skillId;
    }

    public void setSkillId(String skillId) {
        this.skillId = skillId;
    }

    public String getSkillName() {
        return skillName;
    }

    public void setSkillName(String skillName) {
        this.skillName = skillName;
    }

    public String getRequestedBy() {
        return requestedBy;
    }

    public void setRequestedBy(String requestedBy) {
        this.requestedBy = requestedBy;
    }

    public String getApproverId() {
        return approverId;
    }

    public void setApproverId(String approverId) {
        this.approverId = approverId;
    }

    public String getRiskLevel() {
        return riskLevel;
    }

    public void setRiskLevel(String riskLevel) {
        this.riskLevel = riskLevel;
    }

    public String getEvaluationDetails() {
        return evaluationDetails;
    }

    public void setEvaluationDetails(String evaluationDetails) {
        this.evaluationDetails = evaluationDetails;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getRequestReason() {
        return requestReason;
    }

    public void setRequestReason(String requestReason) {
        this.requestReason = requestReason;
    }

    public String getApprovalComments() {
        return approvalComments;
    }

    public void setApprovalComments(String approvalComments) {
        this.approvalComments = approvalComments;
    }

    public LocalDateTime getRequestedAt() {
        return requestedAt;
    }

    public void setRequestedAt(LocalDateTime requestedAt) {
        this.requestedAt = requestedAt;
    }

    public LocalDateTime getApprovedAt() {
        return approvedAt;
    }

    public void setApprovedAt(LocalDateTime approvedAt) {
        this.approvedAt = approvedAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
