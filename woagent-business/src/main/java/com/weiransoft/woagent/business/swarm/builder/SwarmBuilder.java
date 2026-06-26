package com.weiransoft.woagent.business.swarm.builder;

import com.weiransoft.woagent.core.entity.AgentTemplateEntity;
import com.weiransoft.woagent.core.repository.AgentTemplateRepository;
import com.weiransoft.woagent.business.swarm.SwarmManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * SwarmBuilder 服务
 * 根据角色模板自动构建智能体群组
 *
 * 功能：
 * 1. 根据指定的角色模板 ID 列表创建 Swarm 并添加对应 Agent
 * 2. 根据任务需求自动推荐合适的角色模板组合
 * 3. 支持通过角色名称关键字搜索匹配模板
 */
@Service
public class SwarmBuilder {

    private final SwarmManager swarmManager;
    private final AgentTemplateRepository agentTemplateRepository;

    public SwarmBuilder(SwarmManager swarmManager, AgentTemplateRepository agentTemplateRepository) {
        this.swarmManager = swarmManager;
        this.agentTemplateRepository = agentTemplateRepository;
    }

    /**
     * 构建结果
     */
    public static class BuildResult {
        private final String swarmId;
        private final String swarmName;
        private final List<String> agentIds;
        private final List<String> roles;
        private final boolean success;
        private final String message;

        public BuildResult(String swarmId, String swarmName, List<String> agentIds, List<String> roles, boolean success, String message) {
            this.swarmId = swarmId;
            this.swarmName = swarmName;
            this.agentIds = agentIds;
            this.roles = roles;
            this.success = success;
            this.message = message;
        }

        public String getSwarmId() { return swarmId; }
        public String getSwarmName() { return swarmName; }
        public List<String> getAgentIds() { return agentIds; }
        public List<String> getRoles() { return roles; }
        public boolean isSuccess() { return success; }
        public String getMessage() { return message; }

        public static BuildResult success(String swarmId, String swarmName, List<String> agentIds, List<String> roles) {
            return new BuildResult(swarmId, swarmName, agentIds, roles, true, "Swarm 构建成功");
        }

        public static BuildResult failure(String message) {
            return new BuildResult(null, null, new ArrayList<>(), new ArrayList<>(), false, message);
        }
    }

    /**
     * 根据角色模板 ID 列表构建 Swarm
     *
     * @param swarmName Swarm 名称
     * @param description Swarm 描述
     * @param roleTemplateIds 角色模板 ID 列表
     * @return 构建结果
     */
    @Transactional
    public BuildResult buildSwarmWithTemplates(String swarmName, String description, List<String> roleTemplateIds) {
        try {
            if (roleTemplateIds == null || roleTemplateIds.isEmpty()) {
                return BuildResult.failure("角色模板列表不能为空");
            }

            List<AgentTemplateEntity> templates = new ArrayList<>();
            for (String templateId : roleTemplateIds) {
                Optional<AgentTemplateEntity> templateOpt = agentTemplateRepository.findById(templateId);
                if (templateOpt.isEmpty()) {
                    return BuildResult.failure("找不到角色模板: " + templateId);
                }
                templates.add(templateOpt.get());
            }

            String swarmId = "swarm-" + System.currentTimeMillis();
            swarmManager.createSwarm(swarmId, swarmName, description).block();

            List<String> agentIds = new ArrayList<>();
            List<String> roles = new ArrayList<>();

            for (AgentTemplateEntity template : templates) {
                String agentId = createAgentFromTemplate(swarmId, template);
                agentIds.add(agentId);
                roles.add(template.getRole());
            }

            return BuildResult.success(swarmId, swarmName, agentIds, roles);

        } catch (Exception e) {
            return BuildResult.failure("构建 Swarm 失败: " + e.getMessage());
        }
    }

    /**
     * 根据角色名称关键字搜索模板并构建 Swarm
     *
     * @param swarmName Swarm 名称
     * @param description Swarm 描述
     * @param roleKeywords 角色关键字列表 (如: "前端", "后端", "测试")
     * @return 构建结果
     */
    @Transactional
    public BuildResult buildSwarmWithKeywords(String swarmName, String description, List<String> roleKeywords) {
        try {
            List<String> templateIds = new ArrayList<>();

            for (String keyword : roleKeywords) {
                List<AgentTemplateEntity> matchedTemplates = agentTemplateRepository.findBySpecialty(keyword);
                if (matchedTemplates.isEmpty()) {
                    matchedTemplates = agentTemplateRepository.findByCategory(keyword);
                }
                if (matchedTemplates.isEmpty()) {
                    matchedTemplates = agentTemplateRepository.searchByKeyword(keyword);
                }
                if (!matchedTemplates.isEmpty()) {
                    AgentTemplateEntity bestMatch = matchedTemplates.get(0);
                    templateIds.add(bestMatch.getId());
                }
            }

            if (templateIds.isEmpty()) {
                return BuildResult.failure("未找到匹配的角色模板: " + String.join(", ", roleKeywords));
            }

            return buildSwarmWithTemplates(swarmName, description, templateIds);

        } catch (Exception e) {
            return BuildResult.failure("构建 Swarm 失败: " + e.getMessage());
        }
    }

    /**
     * 根据模板创建 Agent 并添加到 Swarm
     */
    private String createAgentFromTemplate(String swarmId, AgentTemplateEntity template) {
        String agentName = template.getName() + "-" + System.currentTimeMillis() % 10000;
        swarmManager.addAgentToSwarm(swarmId, agentName, template.getRole()).block();
        return agentName;
    }

    /**
     * 根据类别获取可用角色模板
     *
     * @param category 类别 (如: engineering, marketing, design)
     * @return 模板列表
     */
    public List<AgentTemplateEntity> getTemplatesByCategory(String category) {
        return agentTemplateRepository.findByCategory(category);
    }

    /**
     * 获取所有内置角色模板
     *
     * @return 内置模板列表
     */
    public List<AgentTemplateEntity> getBuiltinTemplates() {
        return agentTemplateRepository.findByIsBuiltin(true);
    }

    /**
     * 根据角色名称搜索模板
     *
     * @param roleKeyword 角色关键字
     * @return 匹配模板列表
     */
    public List<AgentTemplateEntity> searchTemplates(String roleKeyword) {
        return agentTemplateRepository.searchByKeyword(roleKeyword);
    }

    /**
     * 推荐适合特定任务类型的角色组合
     *
     * @param taskType 任务类型 (如: "web开发", "数据分析", "营销活动")
     * @return 推荐的角色模板 ID 列表
     */
    public List<String> recommendRolesForTask(String taskType) {
        List<String> recommendedTemplateIds = new ArrayList<>();

        switch (taskType.toLowerCase()) {
            case "web开发":
            case "web开发项目":
                recommendedTemplateIds.add("builtin_engineering_frontend_developer");
                recommendedTemplateIds.add("builtin_engineering_backend_developer");
                recommendedTemplateIds.add("builtin_engineering_devops_engineer");
                recommendedTemplateIds.add("builtin_testing_api_tester");
                break;

            case "app开发":
            case "移动开发":
                recommendedTemplateIds.add("builtin_engineering_mobile_developer");
                recommendedTemplateIds.add("builtin_design_ui_designer");
                recommendedTemplateIds.add("builtin_testing_accessibility_auditor");
                break;

            case "数据分析":
            case "数据项目":
                recommendedTemplateIds.add("builtin_specialized_data_scientist");
                recommendedTemplateIds.add("builtin_engineering_data_engineer");
                recommendedTemplateIds.add("builtin_product_trend_researcher");
                break;

            case "营销活动":
            case "市场营销":
                recommendedTemplateIds.add("builtin_marketing_growth_hacker");
                recommendedTemplateIds.add("builtin_marketing_content_creator");
                recommendedTemplateIds.add("builtin_marketing_seo_specialist");
                break;

            case "游戏开发":
                recommendedTemplateIds.add("builtin_game_development_game_designer");
                recommendedTemplateIds.add("builtin_game_development_unity_architect");
                recommendedTemplateIds.add("builtin_game_development_narrative_writer");
                break;

            case "代码审查":
            case "代码审计":
                recommendedTemplateIds.add("builtin_engineering_code_reviewer");
                recommendedTemplateIds.add("builtin_engineering_security_engineer");
                break;

            case "产品设计":
                recommendedTemplateIds.add("builtin_product_product_manager");
                recommendedTemplateIds.add("builtin_design_ui_designer");
                recommendedTemplateIds.add("builtin_design_ux_researcher");
                break;

            default:
                recommendedTemplateIds.add("builtin_engineering_frontend_developer");
                recommendedTemplateIds.add("builtin_engineering_backend_developer");
                break;
        }

        return recommendedTemplateIds;
    }

    /**
     * 根据推荐的角色组合构建 Swarm
     *
     * @param swarmName Swarm 名称
     * @param description Swarm 描述
     * @param taskType 任务类型
     * @return 构建结果
     */
    @Transactional
    public BuildResult buildSwarmForTask(String swarmName, String description, String taskType) {
        List<String> recommendedTemplateIds = recommendRolesForTask(taskType);
        return buildSwarmWithTemplates(swarmName, description, recommendedTemplateIds);
    }
}
