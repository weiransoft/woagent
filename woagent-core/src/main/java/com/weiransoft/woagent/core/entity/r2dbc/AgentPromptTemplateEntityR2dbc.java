package com.weiransoft.woagent.core.entity.r2dbc;

import com.weiransoft.woagent.core.entity.AgentPromptTemplateEntity;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

import java.time.Instant;

/**
 * Agent Prompt 模板 R2DBC 实体
 * 与 JPA 版 {@link AgentPromptTemplateEntity} 共存，提供高频写路径的响应式访问支持
 *
 * 字段名遵循 snake_case 命名（与 JPA @Column 保持一致），确保 DDL 兼容
 * 删除 JPA @PrePersist/@PreUpdate，改为 {@link #applyAuditTimestamps()} 显式调用
 * TemplateType 枚举在 R2DBC 端以 String 形式存储，由 {@link #fromJpa(AgentPromptTemplateEntity)} /
 * {@link #toJpa()} 中手工 Enum.name()/valueOf() 转换，不依赖全局 CustomConversions
 */
@Table("agent_prompt_templates")
public class AgentPromptTemplateEntityR2dbc {

    /**
     * 主键 ID
     */
    @Id
    @Column("id")
    private String id;

    /**
     * 角色类型（如：BOSS, WORKER, ANALYST, CODER 等）
     */
    @Column("role_type")
    private String roleType;

    /**
     * 角色目标描述
     */
    @Column("role_goal")
    private String roleGoal;

    /**
     * Prompt 模板内容
     */
    @Column("template_content")
    private String templateContent;

    /**
     * 模板版本号
     */
    @Column("version")
    private String version;

    /**
     * 是否激活（当前使用的版本）
     * 与 JPA 实体保持一致：基本类型 boolean（非可空）
     */
    @Column("is_active")
    private boolean isActive = true;

    /**
     * 模板类型（SYSTEM: 系统模板，CUSTOM: 自定义模板，DYNAMIC: 动态生成模板）
     * R2DBC 端以 String 形式存储，由 CustomConversions 负责枚举互转
     */
    @Column("template_type")
    private String templateType;

    /**
     * 任务需求描述（用于动态生成 Prompt）
     */
    @Column("task_requirement")
    private String taskRequirement;

    /**
     * 能力要求列表（JSON 格式）
     */
    @Column("capabilities")
    private String capabilities;

    /**
     * 示例输入输出（JSON 格式，用于 few-shot learning）
     */
    @Column("examples")
    private String examples;

    /**
     * 约束条件（JSON 格式）
     */
    @Column("constraints")
    private String constraints;

    /**
     * 输出格式要求
     */
    @Column("output_format")
    private String outputFormat;

    /**
     * 创建者 ID
     */
    @Column("created_by")
    private String createdBy;

    /**
     * 最后更新者 ID
     */
    @Column("updated_by")
    private String updatedBy;

    /**
     * 创建时间
     */
    @Column("created_at")
    private Instant createdAt;

    /**
     * 更新时间
     */
    @Column("updated_at")
    private Instant updatedAt;

    /**
     * 备注说明
     */
    @Column("remark")
    private String remark;

    /**
     * 默认构造方法
     */
    public AgentPromptTemplateEntityR2dbc() {
    }

    /**
     * 从 JPA 版本转换
     * 用于双写期兼容
     *
     * @param jpa JPA 实体
     * @return R2DBC 实体
     */
    public static AgentPromptTemplateEntityR2dbc fromJpa(AgentPromptTemplateEntity jpa) {
        if (jpa == null) {
            return null;
        }
        AgentPromptTemplateEntityR2dbc r2dbc = new AgentPromptTemplateEntityR2dbc();
        r2dbc.setId(jpa.getId());
        r2dbc.setRoleType(jpa.getRoleType());
        r2dbc.setRoleGoal(jpa.getRoleGoal());
        r2dbc.setTemplateContent(jpa.getTemplateContent());
        r2dbc.setVersion(jpa.getVersion());
        r2dbc.setActive(jpa.isActive());
        // Enum 转换为 String
        r2dbc.setTemplateType(jpa.getTemplateType() != null ? jpa.getTemplateType().name() : null);
        r2dbc.setTaskRequirement(jpa.getTaskRequirement());
        r2dbc.setCapabilities(jpa.getCapabilities());
        r2dbc.setExamples(jpa.getExamples());
        r2dbc.setConstraints(jpa.getConstraints());
        r2dbc.setOutputFormat(jpa.getOutputFormat());
        r2dbc.setCreatedBy(jpa.getCreatedBy());
        r2dbc.setUpdatedBy(jpa.getUpdatedBy());
        r2dbc.setCreatedAt(jpa.getCreatedAt());
        r2dbc.setUpdatedAt(jpa.getUpdatedAt());
        r2dbc.setRemark(jpa.getRemark());
        return r2dbc;
    }

    /**
     * 转换为 JPA 版本
     * 用于读取数据后转换为上层业务对象
     *
     * @return JPA 实体
     */
    public AgentPromptTemplateEntity toJpa() {
        AgentPromptTemplateEntity jpa = new AgentPromptTemplateEntity();
        jpa.setId(this.id);
        jpa.setRoleType(this.roleType);
        jpa.setRoleGoal(this.roleGoal);
        jpa.setTemplateContent(this.templateContent);
        jpa.setVersion(this.version);
        jpa.setActive(this.isActive);
        // String 转换为 Enum（防御性 null 处理）
        jpa.setTemplateType(parseTemplateType(this.templateType));
        jpa.setTaskRequirement(this.taskRequirement);
        jpa.setCapabilities(this.capabilities);
        jpa.setExamples(this.examples);
        jpa.setConstraints(this.constraints);
        jpa.setOutputFormat(this.outputFormat);
        jpa.setCreatedBy(this.createdBy);
        jpa.setUpdatedBy(this.updatedBy);
        jpa.setCreatedAt(this.createdAt);
        jpa.setUpdatedAt(this.updatedAt);
        jpa.setRemark(this.remark);
        return jpa;
    }

    /**
     * 解析模板类型字符串为枚举
     * 防御性处理：null 或未知值返回 null，调用方应自行处理
     *
     * @param value 字符串值
     * @return TemplateType 枚举
     */
    private static AgentPromptTemplateEntity.TemplateType parseTemplateType(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return AgentPromptTemplateEntity.TemplateType.valueOf(value);
        } catch (IllegalArgumentException e) {
            // 未知类型返回 null，避免阻断数据读取
            return null;
        }
    }

    /**
     * 应用审计时间戳
     * R2DBC 不支持 JPA 的 @PrePersist/@PreUpdate
     * 由 Service 层在 save 前调用
     */
    public void applyAuditTimestamps() {
        Instant now = Instant.now();
        if (this.createdAt == null) {
            this.createdAt = now;
        }
        this.updatedAt = now;
    }

    // ==================== Getter / Setter ====================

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

    public String getTemplateType() {
        return templateType;
    }

    public void setTemplateType(String templateType) {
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
}
