package com.weiransoft.woagent.core.prompt;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.AgentPromptTemplateEntity;
import com.weiransoft.woagent.core.entity.AgentPromptTemplateEntity.TemplateType;
import com.weiransoft.woagent.core.repository.AgentPromptTemplateRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Agent Prompt 管理服务
 * 
 * 核心功能：
 * 1. 从数据库管理各 Agent 的 Prompt 模板
 * 2. 支持从角色目标获取 Prompt
 * 3. 根据角色模板格式，结合任务需求，编制新的 Agent Prompt
 * 4. 支持模板版本管理
 * 5. 支持动态生成 Prompt
 */
@Service
@Transactional
public class AgentPromptManager {

    private static final Logger log = LoggerFactory.getLogger(AgentPromptManager.class);

    private final AgentPromptTemplateRepository repository;
    private final ObjectMapper objectMapper;

    /**
     * Prompt 变量占位符正则表达式：{{variable_name}}
     */
    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\{\\{(\\w+)\\}\\}");

    public AgentPromptManager(AgentPromptTemplateRepository repository, ObjectMapper objectMapper) {
        this.repository = repository;
        this.objectMapper = objectMapper;
        log.info("AgentPromptManager 初始化完成");
    }

    /**
     * 获取角色的激活 Prompt 模板
     *
     * @param roleType 角色类型
     * @return Prompt 模板，如果不存在则返回 null
     */
    @Transactional(readOnly = true)
    public AgentPromptTemplateEntity getActiveTemplate(String roleType) {
        log.debug("获取角色 {} 的激活 Prompt 模板", roleType);
        return repository.findActiveByRoleType(roleType)
                .orElse(null);
    }

    /**
     * 获取角色的所有 Prompt 模板（按版本降序）
     *
     * @param roleType 角色类型
     * @return 模板列表
     */
    @Transactional(readOnly = true)
    public List<AgentPromptTemplateEntity> getAllTemplates(String roleType) {
        log.debug("获取角色 {} 的所有 Prompt 模板", roleType);
        return repository.findByRoleTypeOrderByVersionDesc(roleType);
    }

    /**
     * 根据角色目标生成 Prompt
     * 
     * @param roleType 角色类型
     * @param roleGoal 角色目标
     * @param capabilities 能力列表
     * @return 生成的 Prompt
     */
    public String generatePromptFromRoleGoal(String roleType, String roleGoal, List<String> capabilities) {
        log.info("根据角色目标生成 Prompt: roleType={}, roleGoal={}", roleType, roleGoal);

        // 构建 Prompt 结构
        StringBuilder prompt = new StringBuilder();

        // 1. 角色定义
        prompt.append("# 角色定义\n\n");
        prompt.append("你是 ").append(roleType).append(" 助手。\n\n");

        // 2. 角色目标
        prompt.append("## 角色目标\n\n");
        prompt.append(roleGoal).append("\n\n");

        // 3. 核心能力
        if (capabilities != null && !capabilities.isEmpty()) {
            prompt.append("## 核心能力\n\n");
            for (int i = 0; i < capabilities.size(); i++) {
                prompt.append((i + 1)).append(". ").append(capabilities.get(i)).append("\n");
            }
            prompt.append("\n");
        }

        // 4. 行为约束
        prompt.append("## 行为约束\n\n");
        prompt.append("1. **安全优先**：绝不执行可能危害系统安全的操作\n");
        prompt.append("2. **透明诚实**：不确定时明确告知用户，不编造信息\n");
        prompt.append("3. **精准简洁**：回答直击要点，避免冗余\n");
        prompt.append("4. **用户导向**：以满足用户需求为首要目标\n\n");

        // 5. 输出格式
        prompt.append("## 输出格式\n\n");
        prompt.append("请按照以下格式输出：\n");
        prompt.append("- 使用清晰的 Markdown 格式\n");
        prompt.append("- 重要信息使用 **加粗** 标注\n");
        prompt.append("- 列表使用数字或项目符号\n");
        prompt.append("- 代码使用代码块包裹\n\n");

        String generatedPrompt = prompt.toString();
        log.info("生成 Prompt 成功，长度：{} 字符", generatedPrompt.length());

        return generatedPrompt;
    }

    /**
     * 根据任务需求编制新的 Agent Prompt
     * 
     * @param roleType 角色类型
     * @param taskRequirement 任务需求
     * @param customCapabilities 自定义能力要求
     * @param examples 示例（可选）
     * @return 编制好的 Prompt
     */
    public String compilePromptForTask(String roleType, String taskRequirement, 
                                       List<String> customCapabilities,
                                       Map<String, String> examples) {
        log.info("为任务编制 Prompt: roleType={}, taskRequirement={}", roleType, taskRequirement);

        // 1. 获取基础模板
        AgentPromptTemplateEntity baseTemplate = getActiveTemplate(roleType);
        
        StringBuilder prompt = new StringBuilder();

        // 2. 如果有基础模板，使用模板内容
        if (baseTemplate != null) {
            log.debug("找到基础模板，版本：{}", baseTemplate.getVersion());
            
            // 替换模板变量
            String templateContent = baseTemplate.getTemplateContent();
            Map<String, String> variables = new HashMap<>();
            variables.put("roleType", roleType);
            variables.put("taskRequirement", taskRequirement);
            
            if (baseTemplate.getRoleGoal() != null) {
                variables.put("roleGoal", baseTemplate.getRoleGoal());
            }
            
            prompt.append(replaceTemplateVariables(templateContent, variables));
            prompt.append("\n\n");
        } else {
            // 3. 没有模板，从头生成
            log.debug("未找到基础模板，从头生成");
            String roleGoal = "根据任务需求完成相关任务";
            prompt.append(generatePromptFromRoleGoal(roleType, roleGoal, customCapabilities));
        }

        // 4. 添加任务特定要求
        prompt.append("## 当前任务需求\n\n");
        prompt.append(taskRequirement).append("\n\n");

        // 5. 添加自定义能力要求
        if (customCapabilities != null && !customCapabilities.isEmpty()) {
            prompt.append("## 任务特定能力要求\n\n");
            for (int i = 0; i < customCapabilities.size(); i++) {
                prompt.append((i + 1)).append(". ").append(customCapabilities.get(i)).append("\n");
            }
            prompt.append("\n");
        }

        // 6. 添加示例（Few-Shot Learning）
        if (examples != null && !examples.isEmpty()) {
            prompt.append("## 示例\n\n");
            int exampleIndex = 1;
            for (Map.Entry<String, String> entry : examples.entrySet()) {
                prompt.append("### 示例 ").append(exampleIndex++).append("\n");
                prompt.append("**输入**:\n").append(entry.getKey()).append("\n\n");
                prompt.append("**输出**:\n").append(entry.getValue()).append("\n\n");
            }
        }

        String compiledPrompt = prompt.toString();
        log.info("编制 Prompt 成功，长度：{} 字符", compiledPrompt.length());

        return compiledPrompt;
    }

    /**
     * 保存新的 Prompt 模板
     *
     * @param roleType 角色类型
     * @param roleGoal 角色目标
     * @param templateContent 模板内容
     * @param version 版本号
     * @param createdBy 创建者
     * @return 保存的模板
     */
    public AgentPromptTemplateEntity saveTemplate(String roleType, String roleGoal, 
                                                   String templateContent, String version,
                                                   String createdBy) {
        log.info("保存 Prompt 模板：roleType={}, version={}, createdBy={}", roleType, version, createdBy);

        // 停用该角色的所有旧模板
        repository.deactivateAllByRoleType(roleType);

        // 创建新模板
        AgentPromptTemplateEntity template = new AgentPromptTemplateEntity();
        template.setRoleType(roleType);
        template.setRoleGoal(roleGoal);
        template.setTemplateContent(templateContent);
        template.setVersion(version);
        template.setActive(true);
        template.setTemplateType(TemplateType.CUSTOM);
        template.setCreatedBy(createdBy);

        AgentPromptTemplateEntity saved = repository.save(template);
        log.info("保存 Prompt 模板成功：id={}", saved.getId());

        return saved;
    }

    /**
     * 保存动态生成的 Prompt 模板
     *
     * @param roleType 角色类型
     * @param roleGoal 角色目标
     * @param taskRequirement 任务需求
     * @param templateContent 模板内容
     * @param createdBy 创建者
     * @return 保存的模板
     */
    public AgentPromptTemplateEntity saveDynamicTemplate(String roleType, String roleGoal,
                                                          String taskRequirement, 
                                                          String templateContent,
                                                          String createdBy) {
        log.info("保存动态 Prompt 模板：roleType={}, taskRequirement={}", roleType, taskRequirement);

        // 生成版本号（使用时间戳）
        String version = "DYNAMIC-" + System.currentTimeMillis();

        AgentPromptTemplateEntity template = new AgentPromptTemplateEntity();
        template.setRoleType(roleType);
        template.setRoleGoal(roleGoal);
        template.setTaskRequirement(taskRequirement);
        template.setTemplateContent(templateContent);
        template.setVersion(version);
        template.setActive(true);
        template.setTemplateType(TemplateType.DYNAMIC);
        template.setCreatedBy(createdBy);

        AgentPromptTemplateEntity saved = repository.save(template);
        log.info("保存动态 Prompt 模板成功：id={}", saved.getId());

        return saved;
    }

    /**
     * 更新模板内容
     *
     * @param templateId 模板 ID
     * @param newContent 新内容
     * @param updatedBy 更新者
     * @return 更新后的模板
     */
    public AgentPromptTemplateEntity updateTemplate(String templateId, String newContent, 
                                                     String updatedBy) {
        log.info("更新 Prompt 模板：templateId={}, updatedBy={}", templateId, updatedBy);

        AgentPromptTemplateEntity template = repository.findById(templateId)
                .orElseThrow(() -> new IllegalArgumentException("模板不存在：" + templateId));

        // 将旧模板设为非激活
        template.setActive(false);

        // 创建新版本
        AgentPromptTemplateEntity newTemplate = new AgentPromptTemplateEntity();
        newTemplate.setRoleType(template.getRoleType());
        newTemplate.setRoleGoal(template.getRoleGoal());
        newTemplate.setTemplateContent(newContent);
        newTemplate.setVersion(incrementVersion(template.getVersion()));
        newTemplate.setActive(true);
        newTemplate.setTemplateType(template.getTemplateType());
        newTemplate.setTaskRequirement(template.getTaskRequirement());
        newTemplate.setCapabilities(template.getCapabilities());
        newTemplate.setExamples(template.getExamples());
        newTemplate.setConstraints(template.getConstraints());
        newTemplate.setOutputFormat(template.getOutputFormat());
        newTemplate.setCreatedBy(updatedBy);

        AgentPromptTemplateEntity saved = repository.save(newTemplate);
        log.info("更新 Prompt 模板成功：newId={}", saved.getId());

        return saved;
    }

    /**
     * 删除模板（逻辑删除，设为非激活）
     *
     * @param templateId 模板 ID
     */
    public void deleteTemplate(String templateId) {
        log.info("删除 Prompt 模板：templateId={}", templateId);

        AgentPromptTemplateEntity template = repository.findById(templateId)
                .orElseThrow(() -> new IllegalArgumentException("模板不存在：" + templateId));

        template.setActive(false);
        repository.save(template);

        log.info("删除 Prompt 模板成功");
    }

    /**
     * 搜索模板
     *
     * @param roleType 角色类型（可选）
     * @param templateType 模板类型（可选）
     * @param isActive 是否激活（可选）
     * @return 模板列表
     */
    @Transactional(readOnly = true)
    public List<AgentPromptTemplateEntity> searchTemplates(String roleType, 
                                                            TemplateType templateType,
                                                            Boolean isActive) {
        log.debug("搜索 Prompt 模板：roleType={}, templateType={}, isActive={}", 
                  roleType, templateType, isActive);
        return repository.searchTemplates(roleType, templateType, isActive);
    }

    /**
     * 根据任务需求查找相关模板
     *
     * @param taskRequirement 任务需求
     * @return 模板列表
     */
    @Transactional(readOnly = true)
    public List<AgentPromptTemplateEntity> findTemplatesByTaskRequirement(String taskRequirement) {
        log.debug("根据任务需求查找模板：taskRequirement={}", taskRequirement);
        return repository.findByTaskRequirementContaining(taskRequirement);
    }

    /**
     * 替换模板中的变量占位符
     *
     * @param template 模板内容
     * @param variables 变量映射
     * @return 替换后的内容
     */
    private String replaceTemplateVariables(String template, Map<String, String> variables) {
        if (template == null || variables == null) {
            return template;
        }

        Matcher matcher = VARIABLE_PATTERN.matcher(template);
        StringBuilder result = new StringBuilder();

        while (matcher.find()) {
            String variableName = matcher.group(1);
            String replacement = variables.getOrDefault(variableName, matcher.group(0));
            matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(result);

        return result.toString();
    }

    /**
     * 版本号递增
     *
     * @param version 当前版本号
     * @return 新版本号
     */
    private String incrementVersion(String version) {
        if (version == null || version.isEmpty()) {
            return "1.0.0";
        }

        // 简单版本递增逻辑（支持 X.Y.Z 格式）
        String[] parts = version.split("\\.");
        if (parts.length >= 3) {
            try {
                int patch = Integer.parseInt(parts[2]);
                parts[2] = String.valueOf(patch + 1);
                return String.join(".", parts);
            } catch (NumberFormatException e) {
                log.warn("版本号解析失败，使用默认版本：{}", version);
            }
        }

        return version + "-updated";
    }

    /**
     * 获取所有角色类型
     *
     * @return 角色类型列表
     */
    @Transactional(readOnly = true)
    public List<String> getAllRoleTypes() {
        log.debug("获取所有角色类型");
        
        // 从所有模板中提取不重复的角色类型
        List<AgentPromptTemplateEntity> allTemplates = repository.findAll();
        return allTemplates.stream()
                .map(AgentPromptTemplateEntity::getRoleType)
                .distinct()
                .sorted()
                .toList();
    }

    /**
     * 统计信息
     *
     * @return 统计 Map
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getStatistics() {
        log.debug("获取统计信息");

        Map<String, Object> stats = new HashMap<>();
        
        // 总模板数
        long totalCount = repository.count();
        stats.put("totalCount", totalCount);

        // 激活模板数
        List<AgentPromptTemplateEntity> activeTemplates = 
            repository.findByTemplateTypeAndIsActiveOrderByRoleType(TemplateType.SYSTEM, true);
        stats.put("activeCount", activeTemplates.size());

        // 按角色类型统计
        List<String> roleTypes = getAllRoleTypes();
        Map<String, Long> roleStats = new HashMap<>();
        for (String roleType : roleTypes) {
            roleStats.put(roleType, repository.countByRoleType(roleType));
        }
        stats.put("roleStats", roleStats);

        return stats;
    }
}
