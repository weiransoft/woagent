package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * Agent Prompt 模板实体
 * 用于存储和管理各 Agent 的 Prompt 模板
 * 
 * 功能：
 * - 支持按角色类型存储 Prompt 模板
 * - 支持模板版本管理
 * - 支持动态生成和更新 Prompt
 * - 支持任务需求驱动的 Prompt 编制
 */
@Entity
@Table(name = "agent_prompt_templates", indexes = {
    @Index(name = "idx_prompt_role", columnList = "role_type"),
    @Index(name = "idx_prompt_version", columnList = "version"),
    @Index(name = "idx_prompt_active", columnList = "is_active"),
    @Index(name = "idx_prompt_created", columnList = "created_at")
})
public class AgentPromptTemplateEntity {

    /**
     * 主键 ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36)
    private String id;

    /**
     * 角色类型（如：BOSS, WORKER, ANALYST, CODER 等）
     */
    @Column(name = "role_type", length = 100, nullable = false)
    private String roleType;

    /**
     * 角色目标描述
     */
    @Column(name = "role_goal", length = 2000, nullable = false)
    private String roleGoal;

    /**
     * Prompt 模板内容
     */
    @Column(name = "template_content", length = 10000, nullable = false)
    private String templateContent;

    /**
     * 模板版本号
     */
    @Column(name = "version", length = 20, nullable = false)
    private String version;

    /**
     * 是否激活（当前使用的版本）
     */
    @Column(name = "is_active", nullable = false)
    private boolean isActive = true;

    /**
     * 模板类型（SYSTEM: 系统模板，CUSTOM: 自定义模板）
     */
    @Column(name = "template_type", length = 20, nullable = false)
    @Enumerated(EnumType.STRING)
    private TemplateType templateType;

    /**
     * 任务需求描述（用于动态生成 Prompt）
     */
    @Column(name = "task_requirement", length = 2000)
    private String taskRequirement;

    /**
     * 能力要求列表（JSON 格式）
     */
    @Column(name = "capabilities", length = 4000)
    private String capabilities;

    /**
     * 示例输入输出（JSON 格式，用于 few-shot learning）
     */
    @Column(name = "examples", length = 8000)
    private String examples;

    /**
     * 约束条件（JSON 格式）
     */
    @Column(name = "constraints", length = 4000)
    private String constraints;

    /**
     * 输出格式要求
     */
    @Column(name = "output_format", length = 2000)
    private String outputFormat;

    /**
     * 创建者 ID
     */
    @Column(name = "created_by", length = 36)
    private String createdBy;

    /**
     * 最后更新者 ID
     */
    @Column(name = "updated_by", length = 36)
    private String updatedBy;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * 备注说明
     */
    @Column(name = "remark", length = 1000)
    private String remark;

    public enum TemplateType {
        SYSTEM,   // 系统内置模板
        CUSTOM,   // 用户自定义模板
        DYNAMIC   // 动态生成模板
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    // Getters and Setters

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getRoleType() {
        return roleType;
    }

    public void setRoleType(String roleType) {
        this.roleType = roleType;
    }

    public String getRoleGoal() {
        return roleGoal;
    }

    public void setRoleGoal(String roleGoal) {
        this.roleGoal = roleGoal;
    }

    public String getTemplateContent() {
        return templateContent;
    }

    public void setTemplateContent(String templateContent) {
        this.templateContent = templateContent;
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
    }

    public boolean isActive() {
        return isActive;
    }

    public void setActive(boolean active) {
        isActive = active;
    }

    public TemplateType getTemplateType() {
        return templateType;
    }

    public void setTemplateType(TemplateType templateType) {
        this.templateType = templateType;
    }

    public String getTaskRequirement() {
        return taskRequirement;
    }

    public void setTaskRequirement(String taskRequirement) {
        this.taskRequirement = taskRequirement;
    }

    public String getCapabilities() {
        return capabilities;
    }

    public void setCapabilities(String capabilities) {
        this.capabilities = capabilities;
    }

    public String getExamples() {
        return examples;
    }

    public void setExamples(String examples) {
        this.examples = examples;
    }

    public String getConstraints() {
        return constraints;
    }

    public void setConstraints(String constraints) {
        this.constraints = constraints;
    }

    public String getOutputFormat() {
        return outputFormat;
    }

    public void setOutputFormat(String outputFormat) {
        this.outputFormat = outputFormat;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public String getUpdatedBy() {
        return updatedBy;
    }

    public void setUpdatedBy(String updatedBy) {
        this.updatedBy = updatedBy;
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

    public String getRemark() {
        return remark;
    }

    public void setRemark(String remark) {
        this.remark = remark;
    }

    @Override
    public String toString() {
        return "AgentPromptTemplateEntity{" +
                "id='" + id + '\'' +
                ", roleType='" + roleType + '\'' +
                ", version='" + version + '\'' +
                ", isActive=" + isActive +
                ", templateType=" + templateType +
                ", createdAt=" + createdAt +
                '}';
    }
}
