package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 审批策略实体类，对应数据库 approval_policies 表
 * 使用 JPA 注解进行 ORM 映射
 */
@Entity
@Table(name = "approval_policies")
public class ApprovalPolicyEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(length = 50, unique = true)
    private String category;
    
    @Column(name = "require_boss_approval", length = 10)
    private String requireBossApproval;
    
    @Column(name = "require_admin_approval", length = 10)
    private String requireAdminApproval;
    
    @Column(name = "require_user_approval", length = 10)
    private String requireUserApproval;
    
    @Column(name = "max_approval_level", length = 20)
    private String maxApprovalLevel;
    
    @Column(name = "approval_timeout_hours")
    private Integer approvalTimeoutHours;
    
    @Column(name = "allow_self_approval")
    private Boolean allowSelfApproval;
    
    @Column(name = "created_at")
    private LocalDateTime createdAt;
    
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    public ApprovalPolicyEntity() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getRequireBossApproval() { return requireBossApproval; }
    public void setRequireBossApproval(String requireBossApproval) { this.requireBossApproval = requireBossApproval; }
    public String getRequireAdminApproval() { return requireAdminApproval; }
    public void setRequireAdminApproval(String requireAdminApproval) { this.requireAdminApproval = requireAdminApproval; }
    public String getRequireUserApproval() { return requireUserApproval; }
    public void setRequireUserApproval(String requireUserApproval) { this.requireUserApproval = requireUserApproval; }
    public String getMaxApprovalLevel() { return maxApprovalLevel; }
    public void setMaxApprovalLevel(String maxApprovalLevel) { this.maxApprovalLevel = maxApprovalLevel; }
    public Integer getApprovalTimeoutHours() { return approvalTimeoutHours; }
    public void setApprovalTimeoutHours(Integer approvalTimeoutHours) { this.approvalTimeoutHours = approvalTimeoutHours; }
    public Boolean getAllowSelfApproval() { return allowSelfApproval; }
    public void setAllowSelfApproval(Boolean allowSelfApproval) { this.allowSelfApproval = allowSelfApproval; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
