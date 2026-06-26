package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * 审批历史实体类，对应数据库 approval_history 表
 * 使用 JPA 注解进行 ORM 映射
 */
@Entity
@Table(name = "approval_history")
public class ApprovalHistoryEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(name = "approval_id", length = 36)
    private String approvalId;
    
    @Column(length = 50)
    private String action;
    
    @Column(name = "operator_id", length = 100)
    private String operatorId;
    
    @Column(name = "operator_role", length = 50)
    private String operatorRole;
    
    @Column(columnDefinition = "TEXT")
    private String comment;
    
    @Column
    private LocalDateTime timestamp;

    public ApprovalHistoryEntity() {
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getApprovalId() { return approvalId; }
    public void setApprovalId(String approvalId) { this.approvalId = approvalId; }
    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }
    public String getOperatorId() { return operatorId; }
    public void setOperatorId(String operatorId) { this.operatorId = operatorId; }
    public String getOperatorRole() { return operatorRole; }
    public void setOperatorRole(String operatorRole) { this.operatorRole = operatorRole; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
    public LocalDateTime getTimestamp() { return timestamp; }
    public void setTimestamp(LocalDateTime timestamp) { this.timestamp = timestamp; }
}
