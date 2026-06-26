package com.weiransoft.woagent.business.template;

import com.weiransoft.woagent.business.tools.smart.SmartToolManager;
import com.weiransoft.woagent.core.provider.ModelCaller;
import com.weiransoft.woagent.core.provider.ModelProvider;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.connector.ModelConnector;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.*;

/**
 * 智能体模板生成器
 * 支持 LLM 自动生成符合 WoAgent 模板的智能体 prompt
 * 从 YAML 配置文件加载预定义的智能体模板
 */
@Component
public class AgentTemplateGenerator {

    private static final Logger logger = LoggerFactory.getLogger(AgentTemplateGenerator.class);

    /**
     * 智能工具管理器
     */
    private final SmartToolManager smartToolManager;

    /**
     * 模型调用器
     */
    private final ModelCaller modelCaller;

    /**
     * 模型供应商管理器
     */
    private final ModelProviderManager modelProviderManager;

    /**
     * 智能体模板配置属性
     */
    private final AgentTemplateProperties templateProperties;

    /**
     * 预定义的智能体角色模板
     */
    private final Map<String, AgentTemplate> roleTemplates;

    /**
     * 构造方法
     * @param smartToolManager 智能工具管理器
     * @param modelCaller 模型调用器
     * @param modelProviderManager 模型供应商管理器
     * @param templateProperties 智能体模板配置属性
     */
    public AgentTemplateGenerator(
            SmartToolManager smartToolManager,
            ModelCaller modelCaller,
            ModelProviderManager modelProviderManager,
            AgentTemplateProperties templateProperties) {
        this.smartToolManager = smartToolManager;
        this.modelCaller = modelCaller;
        this.modelProviderManager = modelProviderManager;
        this.templateProperties = templateProperties;
        this.roleTemplates = initializeRoleTemplates();
    }

    /**
     * 初始化角色模板
     * 从 YAML 配置文件加载预定义的智能体模板
     * @return 角色模板映射
     */
    private Map<String, AgentTemplate> initializeRoleTemplates() {
        Map<String, AgentTemplate> templates = new HashMap<>();

        try {
            // 从配置属性中加载模板
            Map<String, AgentTemplateProperties.TemplateConfig> configTemplates = templateProperties.getTemplates();

            if (configTemplates != null && !configTemplates.isEmpty()) {
                for (Map.Entry<String, AgentTemplateProperties.TemplateConfig> entry : configTemplates.entrySet()) {
                    String templateKey = entry.getKey();
                    AgentTemplateProperties.TemplateConfig config = entry.getValue();

                    // 将配置转换为 AgentTemplate
                    AgentTemplate template = convertConfigToTemplate(config);
                    templates.put(templateKey, template);

                    logger.info("已加载智能体模板: {} - {}", templateKey, template.getRole());
                }

                logger.info("从配置文件加载了 {} 个智能体模板", templates.size());
            } else {
                logger.warn("配置文件中没有找到智能体模板");
            }

        } catch (Exception e) {
            logger.error("初始化智能体模板失败: {}", e.getMessage(), e);
        }

        return templates;
    }

    /**
     * 将配置转换为 AgentTemplate
     * @param config 模板配置
     * @return 智能体模板
     */
    private AgentTemplate convertConfigToTemplate(AgentTemplateProperties.TemplateConfig config) {
        AgentTemplate template = new AgentTemplate();
        template.setType(config.getType());
        template.setRole(config.getRole());
        template.setDescription(config.getDescription());
        template.setCapabilities(config.getCapabilities());
        template.setAvailableTools(config.getAvailableTools());
        template.setConstraints(config.getConstraints());
        template.setSystemPrompt(config.getSystemPrompt());
        return template;
    }

    /**
     * 根据角色生成智能体模板
     * @param role 角色
     * @param customPrompt 自定义提示词（可选）
     * @return 智能体模板
     */
    public Mono<AgentTemplate> generateTemplateByRole(String role, String customPrompt) {
        return Mono.fromCallable(() -> {
            logger.info("根据角色生成智能体模板: {}", role);

            // 获取预定义的角色模板
            AgentTemplate template = roleTemplates.get(role.toLowerCase());
            if (template == null) {
                logger.warn("未找到角色 {} 的预定义模板，使用通用模板", role);
                template = createGenericTemplate(role);
            }

            // 如果有自定义提示词，更新系统提示词
            if (customPrompt != null && !customPrompt.isEmpty()) {
                template.setSystemPrompt(customPrompt);
            } else if (template.getSystemPrompt() == null || template.getSystemPrompt().isEmpty()) {
                // 如果没有系统提示词，生成默认系统提示词
                template.setSystemPrompt(generateSystemPrompt(template));
            }

            // 生成智能体ID
            template.setAgentId("AGENT_" + UUID.randomUUID().toString().substring(0, 8));
            template.setName(template.getRole() + " Agent");

            return template;
        });
    }

    /**
     * 使用 LLM 生成智能体模板
     * @param description 智能体描述
     * @param capabilities 能力列表
     * @param provider 模型供应商
     * @param model 模型名称
     * @return 智能体模板
     */
    public Mono<AgentTemplate> generateTemplateWithLLM(
            String description,
            List<String> capabilities,
            String provider,
            String model) {
        return Mono.fromCallable(() -> {
            logger.info("使用 LLM 生成智能体模板: {}", description);

            try {
                // 获取模型供应商和连接器
                ModelProvider modelProvider = modelProviderManager.getProvider(provider).block();
                if (modelProvider == null) {
                    modelProvider = modelProviderManager.getProvider("OpenAI").block();
                }
                if (modelProvider == null) {
                    throw new RuntimeException("无可用的模型供应商");
                }

                ModelConnector connector = modelProvider.getConnector();
                if (connector == null) {
                    throw new RuntimeException("模型连接器不存在");
                }

                // 构建生成提示词
                String prompt = buildTemplateGenerationPrompt(description, capabilities);

                // 构建模型请求
                ModelCaller.ModelRequest request = new ModelCaller.ModelRequest.Builder()
                        .providerName(provider)
                        .modelName(model)
                        .prompt(prompt)
                        .timeout(Duration.ofSeconds(60))
                        .build();

                // 执行模型调用
                var response = modelCaller.call(modelProvider, connector, request).block();

                if (response != null && response.isSuccess() && response.getOutput() != null) {
                    // 解析 LLM 输出为模板
                    AgentTemplate template = parseLLMTemplateOutput(response.getOutput());
                    return template;
                } else {
                    throw new RuntimeException("LLM 生成模板失败");
                }

            } catch (Exception e) {
                logger.error("使用 LLM 生成智能体模板失败: {}", e.getMessage(), e);
                throw new RuntimeException("生成模板失败: " + e.getMessage());
            }
        });
    }

    /**
     * 生成系统提示词
     * @param template 智能体模板
     * @return 系统提示词
     */
    private String generateSystemPrompt(AgentTemplate template) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("# WoAgent 智能体系统指令\n\n");
        prompt.append("## 角色定义\n");
        prompt.append("你是一个 ").append(template.getRole()).append(" 智能体。\n");
        prompt.append("**描述**: ").append(template.getDescription()).append("\n\n");

        prompt.append("## 核心能力\n");
        if (template.getCapabilities() != null && !template.getCapabilities().isEmpty()) {
            for (String capability : template.getCapabilities()) {
                prompt.append("- ").append(capability).append("\n");
            }
        }
        prompt.append("\n");

        prompt.append("## 行为约束\n");
        if (template.getConstraints() != null && !template.getConstraints().isEmpty()) {
            for (String constraint : template.getConstraints()) {
                prompt.append("- ").append(constraint).append("\n");
            }
        }
        prompt.append("\n");

        prompt.append("## 工具使用指南\n");
        prompt.append("你可以使用以下工具来完成你的任务：\n");
        if (template.getAvailableTools() != null && !template.getAvailableTools().isEmpty()) {
            for (String toolName : template.getAvailableTools()) {
                prompt.append("- `").append(toolName).append("`\n");
            }
        }
        prompt.append("\n");

        prompt.append("## 工作原则\n");
        prompt.append("- **专业性**：保持专业态度，提供准确、可靠的信息\n");
        prompt.append("- **协作性**：善于团队协作，合理分配任务\n");
        prompt.append("- **效率性**：快速响应，高效完成任务\n");
        prompt.append("- **可靠性**：确保信息来源可靠，结论有依据\n");
        prompt.append("- **创新性**：灵活应对复杂问题，提供创新解决方案\n\n");

        prompt.append("## 输出格式\n");
        prompt.append("根据任务需求和工具执行结果，提供专业、全面的总结回答。\n");
        prompt.append("如果使用了工具，要在总结中包含工具执行的关键信息。\n\n");

        prompt.append("## 注意事项\n");
        prompt.append("- 严格遵循工具使用格式，确保工具调用的正确性\n");
        prompt.append("- 保持语言简洁明了，避免冗长的表述\n");
        prompt.append("- 对于不确定的信息，要明确说明并使用工具验证\n");
        prompt.append("- 保护用户隐私，不泄露敏感信息\n");
        prompt.append("- 持续学习和改进，不断优化工作方式\n");

        return prompt.toString();
    }

    /**
     * 构建模板生成提示词
     * @param description 智能体描述
     * @param capabilities 能力列表
     * @return 生成提示词
     */
    private String buildTemplateGenerationPrompt(String description, List<String> capabilities) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("# 智能体模板生成任务\n\n");
        prompt.append("请根据以下信息生成一个符合 WoAgent 智能体模板的 JSON 对象：\n\n");

        prompt.append("## 智能体描述\n");
        prompt.append(description).append("\n\n");

        prompt.append("## 核心能力\n");
        if (capabilities != null && !capabilities.isEmpty()) {
            for (String capability : capabilities) {
                prompt.append("- ").append(capability).append("\n");
            }
        }
        prompt.append("\n");

        prompt.append("## 可用工具\n");
        prompt.append(smartToolManager.generateToolInstructionsForLLM()).append("\n");

        prompt.append("## 输出格式\n");
        prompt.append("请以 JSON 格式输出智能体模板，包含以下字段：\n");
        prompt.append("{\n");
        prompt.append("  \"type\": \"智能体类型\",\n");
        prompt.append("  \"role\": \"智能体角色\",\n");
        prompt.append("  \"description\": \"智能体描述\",\n");
        prompt.append("  \"capabilities\": [\"能力1\", \"能力2\", ...],\n");
        prompt.append("  \"availableTools\": [\"工具1\", \"工具2\", ...],\n");
        prompt.append("  \"constraints\": [\"约束1\", \"约束2\", ...]\n");
        prompt.append("}\n\n");

        prompt.append("请确保输出是有效的 JSON 格式，只包含上述字段。");

        return prompt.toString();
    }

    /**
     * 解析 LLM 模板输出
     * @param llmOutput LLM 输出
     * @return 智能体模板
     */
    private AgentTemplate parseLLMTemplateOutput(String llmOutput) {
        // 简化处理，实际应该使用 JSON 解析库
        AgentTemplate template = new AgentTemplate();
        template.setAgentId("AGENT_" + UUID.randomUUID().toString().substring(0, 8));
        template.setName("Generated Agent");
        template.setType("custom");
        template.setRole("Custom Agent");
        template.setDescription("LLM 生成的智能体");
        template.setSystemPrompt(llmOutput);
        return template;
    }

    /**
     * 创建通用模板
     * @param role 角色
     * @return 通用模板
     */
    private AgentTemplate createGenericTemplate(String role) {
        AgentTemplate template = new AgentTemplate();
        template.setType("generic");
        template.setRole(role);
        template.setDescription("通用智能体，可根据需求定制");
        template.setCapabilities(Arrays.asList("通用任务处理", "问题解决", "信息检索"));
        template.setAvailableTools(Arrays.asList("memory_manage", "task_manage"));
        template.setConstraints(Arrays.asList("遵循用户指令", "提供准确信息", "保持专业态度"));
        return template;
    }

    /**
     * 获取所有可用角色
     * @return 角色列表
     */
    public List<String> getAvailableRoles() {
        return new ArrayList<>(roleTemplates.keySet());
    }

    /**
     * 获取角色模板
     * @param role 角色
     * @return 角色模板
     */
    public AgentTemplate getRoleTemplate(String role) {
        return roleTemplates.get(role.toLowerCase());
    }
}
