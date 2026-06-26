package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.List;

/**
 * 智能体模板实体
 *
 * 存储系统内置和自定义的智能体模板配置
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
@Entity
@Table(name = "agent_template", indexes = {
    @Index(name = "idx_template_type", columnList = "type"),
    @Index(name = "idx_template_category", columnList = "category"),
    @Index(name = "idx_template_status", columnList = "status")
})
public class AgentTemplateEntity {

    /**
     * 模板唯一标识符
     */
    @Id
    @Column(name = "id", length = 64)
    private String id;

    /**
     * 模板名称
     */
    @Column(name = "name", length = 128, nullable = false)
    private String name;

    /**
     * 模板类型
     * 如: product_owner, scrum_master, developer, analyst, coordinator
     */
    @Column(name = "type", length = 64, nullable = false)
    private String type;

    /**
     * 模板角色
     * 如: Product Owner, Scrum Master, Developer
     */
    @Column(name = "role", length = 128, nullable = false)
    private String role;

    /**
     * 模板描述
     */
    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    /**
     * 模板分类
     * 如: engineering, marketing, design, product, testing, support
     */
    @Column(name = "category", length = 64)
    private String category;

    /**
     * 专业领域
     * 如: 前端开发, 后端架构, 数据分析
     */
    @Column(name = "specialty", length = 128)
    private String specialty;

    /**
     * 能力列表 (JSON 数组)
     */
    @Column(name = "capabilities", columnDefinition = "TEXT")
    private String capabilities;

    /**
     * 系统提示词
     */
    @Column(name = "system_prompt", columnDefinition = "LONGTEXT")
    private String systemPrompt;

    /**
     * 可用工具列表 (JSON 数组)
     */
    @Column(name = "available_tools", columnDefinition = "TEXT")
    private String availableTools;

    /**
     * 行为约束 (JSON 数组)
     */
    @Column(name = "constraints", columnDefinition = "TEXT")
    private String constraints;

    /**
     * 工作流程描述
     */
    @Column(name = "workflow", columnDefinition = "TEXT")
    private String workflow;

    /**
     * 交付物模板
     */
    @Column(name = "deliverables", columnDefinition = "TEXT")
    private String deliverables;

    /**
     * 成功指标
     */
    @Column(name = "success_criteria", columnDefinition = "TEXT")
    private String successCriteria;

    /**
     * 沟通风格
     */
    @Column(name = "communication_style", length = 256)
    private String communicationStyle;

    /**
     * 人格特征
     */
    @Column(name = "personality", length = 256)
    private String personality;

    /**
     * 是否为系统内置模板
     */
    @Column(name = "is_builtin", nullable = false)
    private Boolean isBuiltin = false;

    /**
     * 是否启用
     */
    @Column(name = "status", nullable = false)
    private Boolean status = true;

    /**
     * 模板版本
     */
    @Column(name = "version", length = 32)
    private String version = "1.0";

    /**
     * 使用次数统计
     */
    @Column(name = "usage_count")
    private Integer usageCount = 0;

    /**
     * 用户评分 (1-5)
     */
    @Column(name = "rating")
    private Double rating;

    /**
     * 标签列表 (JSON 数组)
     */
    @Column(name = "tags", length = 512)
    private String tags;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private Instant updatedAt;

    /**
     * 创建者ID
     */
    @Column(name = "creator_id", length = 64)
    private String creatorId;

    /**
     * 获取ID
     * @return ID
     */
    public String getId() {
        return id;
    }

    /**
     * 设置ID
     * @param id ID
     */
    public void setId(String id) {
        this.id = id;
    }

    /**
     * 获取模板名称
     * @return 模板名称
     */
    public String getName() {
        return name;
    }

    /**
     * 设置模板名称
     * @param name 模板名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 获取模板类型
     * @return 模板类型
     */
    public String getType() {
        return type;
    }

    /**
     * 设置模板类型
     * @param type 模板类型
     */
    public void setType(String type) {
        this.type = type;
    }

    /**
     * 获取模板角色
     * @return 模板角色
     */
    public String getRole() {
        return role;
    }

    /**
     * 设置模板角色
     * @param role 模板角色
     */
    public void setRole(String role) {
        this.role = role;
    }

    /**
     * 获取模板描述
     * @return 模板描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置模板描述
     * @param description 模板描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取模板分类
     * @return 模板分类
     */
    public String getCategory() {
        return category;
    }

    /**
     * 设置模板分类
     * @param category 模板分类
     */
    public void setCategory(String category) {
        this.category = category;
    }

    /**
     * 获取专业领域
     * @return 专业领域
     */
    public String getSpecialty() {
        return specialty;
    }

    /**
     * 设置专业领域
     * @param specialty 专业领域
     */
    public void setSpecialty(String specialty) {
        this.specialty = specialty;
    }

    /**
     * 获取能力列表
     * @return 能力列表
     */
    public String getCapabilities() {
        return capabilities;
    }

    /**
     * 设置能力列表
     * @param capabilities 能力列表
     */
    public void setCapabilities(String capabilities) {
        this.capabilities = capabilities;
    }

    /**
     * 获取系统提示词
     * @return 系统提示词
     */
    public String getSystemPrompt() {
        return systemPrompt;
    }

    /**
     * 设置系统提示词
     * @param systemPrompt 系统提示词
     */
    public void setSystemPrompt(String systemPrompt) {
        this.systemPrompt = systemPrompt;
    }

    /**
     * 获取可用工具列表
     * @return 可用工具列表
     */
    public String getAvailableTools() {
        return availableTools;
    }

    /**
     * 设置可用工具列表
     * @param availableTools 可用工具列表
     */
    public void setAvailableTools(String availableTools) {
        this.availableTools = availableTools;
    }

    /**
     * 获取行为约束
     * @return 行为约束
     */
    public String getConstraints() {
        return constraints;
    }

    /**
     * 设置行为约束
     * @param constraints 行为约束
     */
    public void setConstraints(String constraints) {
        this.constraints = constraints;
    }

    /**
     * 获取工作流程
     * @return 工作流程
     */
    public String getWorkflow() {
        return workflow;
    }

    /**
     * 设置工作流程
     * @param workflow 工作流程
     */
    public void setWorkflow(String workflow) {
        this.workflow = workflow;
    }

    /**
     * 获取交付物模板
     * @return 交付物模板
     */
    public String getDeliverables() {
        return deliverables;
    }

    /**
     * 设置交付物模板
     * @param deliverables 交付物模板
     */
    public void setDeliverables(String deliverables) {
        this.deliverables = deliverables;
    }

    /**
     * 获取成功指标
     * @return 成功指标
     */
    public String getSuccessCriteria() {
        return successCriteria;
    }

    /**
     * 设置成功指标
     * @param successCriteria 成功指标
     */
    public void setSuccessCriteria(String successCriteria) {
        this.successCriteria = successCriteria;
    }

    /**
     * 获取沟通风格
     * @return 沟通风格
     */
    public String getCommunicationStyle() {
        return communicationStyle;
    }

    /**
     * 设置沟通风格
     * @param communicationStyle 沟通风格
     */
    public void setCommunicationStyle(String communicationStyle) {
        this.communicationStyle = communicationStyle;
    }

    /**
     * 获取人格特征
     * @return 人格特征
     */
    public String getPersonality() {
        return personality;
    }

    /**
     * 设置人格特征
     * @param personality 人格特征
     */
    public void setPersonality(String personality) {
        this.personality = personality;
    }

    /**
     * 获取是否为内置模板
     * @return 是否为内置模板
     */
    public Boolean getIsBuiltin() {
        return isBuiltin;
    }

    /**
     * 设置是否为内置模板
     * @param isBuiltin 是否为内置模板
     */
    public void setIsBuiltin(Boolean isBuiltin) {
        this.isBuiltin = isBuiltin;
    }

    /**
     * 获取状态
     * @return 状态
     */
    public Boolean getStatus() {
        return status;
    }

    /**
     * 设置状态
     * @param status 状态
     */
    public void setStatus(Boolean status) {
        this.status = status;
    }

    /**
     * 获取版本
     * @return 版本
     */
    public String getVersion() {
        return version;
    }

    /**
     * 设置版本
     * @param version 版本
     */
    public void setVersion(String version) {
        this.version = version;
    }

    /**
     * 获取使用次数
     * @return 使用次数
     */
    public Integer getUsageCount() {
        return usageCount;
    }

    /**
     * 设置使用次数
     * @param usageCount 使用次数
     */
    public void setUsageCount(Integer usageCount) {
        this.usageCount = usageCount;
    }

    /**
     * 获取评分
     * @return 评分
     */
    public Double getRating() {
        return rating;
    }

    /**
     * 设置评分
     * @param rating 评分
     */
    public void setRating(Double rating) {
        this.rating = rating;
    }

    /**
     * 获取标签列表
     * @return 标签列表
     */
    public String getTags() {
        return tags;
    }

    /**
     * 设置标签列表
     * @param tags 标签列表
     */
    public void setTags(String tags) {
        this.tags = tags;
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
     * 获取更新时间
     * @return 更新时间
     */
    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置更新时间
     * @param updatedAt 更新时间
     */
    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * 获取创建者ID
     * @return 创建者ID
     */
    public String getCreatorId() {
        return creatorId;
    }

    /**
     * 设置创建者ID
     * @param creatorId 创建者ID
     */
    public void setCreatorId(String creatorId) {
        this.creatorId = creatorId;
    }

    /**
     * 预持久化和预更新回调
     */
    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = Instant.now();
        }
        if (id == null || id.isEmpty()) {
            id = java.util.UUID.randomUUID().toString().replace("-", "");
        }
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }
}
