package com.weiransoft.woagent.business.skill;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;
import lombok.RequiredArgsConstructor;

/**
 * 技能定义
 * 定义可复用的技能模板
 * 
 * 根据技能模块 PRD，Skill 用于：
 * - 封装可复用的能力
 * - 定义技能参数和输出
 * - 支持技能组合和依赖
 */
@Getter
@Setter
@ToString
@RequiredArgsConstructor
public class Skill {

    /**
     * 技能 ID
     */
    private String skillId;

    /**
     * 技能名称
     */
    private String name;

    /**
     * 技能描述
     */
    private String description;

    /**
     * 技能版本
     */
    private String version;

    /**
     * 技能类别
     */
    private String category;

    /**
     * 技能标签
     */
    private final List<String> tags;

    /**
     * 输入参数定义
     */
    private final List<SkillParameter> inputParameters;

    /**
     * 输出参数定义
     */
    private final List<SkillParameter> outputParameters;

    /**
     * 技能步骤
     */
    private final List<SkillStep> steps;

    /**
     * 依赖技能
     */
    private final List<String> dependencies;

    /**
     * 技能元数据
     */
    private final Map<String, Object> metadata;

    /**
     * 创建时间
     */
    private final Instant createdAt;

    /**
     * 更新时间
     */
    private Instant updatedAt;

    /**
     * 创建者
     */
    private String createdBy;

    /**
     * 是否启用
     */
    private boolean enabled;

    /**
     * 允许的工具列表 (Claude 风格)
     * 格式: Bash(npx agent-browser:*), Bash(agent-browser:*)
     */
    private List<String> allowedTools;

    /**
     * 构造方法
     * 
     * @param name 技能名称
     * @param description 技能描述
     */
    public Skill(String name, String description) {
        this.skillId = UUID.randomUUID().toString();
        this.name = name;
        this.description = description;
        this.version = "1.0.0";
        this.tags = new ArrayList<>();
        this.inputParameters = new ArrayList<>();
        this.outputParameters = new ArrayList<>();
        this.steps = new ArrayList<>();
        this.dependencies = new ArrayList<>();
        this.metadata = new ConcurrentHashMap<>();
        this.createdAt = Instant.now();
        this.updatedAt = Instant.now();
        this.enabled = true;
        this.allowedTools = new ArrayList<>();
    }

    /**
     * 创建技能（静态工厂方法）
     * 
     * @param name 技能名称
     * @param description 技能描述
     * @return 技能实例
     */
    public static Skill create(String name, String description) {
        return new Skill(name, description);
    }

    /**
     * 添加输入参数
     * 
     * @param parameter 参数定义
     */
    public void addInputParameter(SkillParameter parameter) {
        inputParameters.add(parameter);
        updateLastModified();
    }

    /**
     * 添加输出参数
     * 
     * @param parameter 参数定义
     */
    public void addOutputParameter(SkillParameter parameter) {
        outputParameters.add(parameter);
        updateLastModified();
    }

    /**
     * 添加步骤
     * 
     * @param step 步骤
     */
    public void addStep(SkillStep step) {
        steps.add(step);
        updateLastModified();
    }

    /**
     * 添加依赖
     * 
     * @param skillId 技能 ID
     */
    public void addDependency(String skillId) {
        if (!dependencies.contains(skillId)) {
            dependencies.add(skillId);
            updateLastModified();
        }
    }

    /**
     * 添加标签
     * 
     * @param tag 标签
     */
    public void addTag(String tag) {
        if (!tags.contains(tag)) {
            tags.add(tag);
        }
    }

    /**
     * 设置元数据
     * 
     * @param key 键
     * @param value 值
     */
    public void setMetadata(String key, Object value) {
        metadata.put(key, value);
        updateLastModified();
    }

    /**
     * 更新最后修改时间
     */
    public void updateLastModified() {
        this.updatedAt = Instant.now();
    }

    /**
     * 禁用技能
     */
    public void disable() {
        this.enabled = false;
        updateLastModified();
    }

    /**
     * 启用技能
     */
    public void enable() {
        this.enabled = true;
        updateLastModified();
    }

    // Getters and Setters

    public String getSkillId() {
        return skillId;
    }

    public void setSkillId(String skillId) {
        this.skillId = skillId;
        updateLastModified();
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
        updateLastModified();
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
        updateLastModified();
    }

    public String getVersion() {
        return version;
    }

    public void setVersion(String version) {
        this.version = version;
        updateLastModified();
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
        updateLastModified();
    }

    public List<String> getTags() {
        return tags;
    }

    public List<SkillParameter> getInputParameters() {
        return inputParameters;
    }

    public List<SkillParameter> getOutputParameters() {
        return outputParameters;
    }

    public List<SkillStep> getSteps() {
        return steps;
    }

    public List<String> getDependencies() {
        return dependencies;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public void setCreatedBy(String createdBy) {
        this.createdBy = createdBy;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public List<String> getAllowedTools() {
        return allowedTools;
    }

    public void setAllowedTools(List<String> allowedTools) {
        this.allowedTools = allowedTools;
    }
}
