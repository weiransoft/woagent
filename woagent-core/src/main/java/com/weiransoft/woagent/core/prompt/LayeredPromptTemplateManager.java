package com.weiransoft.woagent.core.prompt;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 分层 System Prompt 模板管理器
 *
 * 设计目标：
 * 1. 构建角色层/约束层/格式层/任务层的分层 Prompt 模板
 * 2. 与现有 PromptOptimizer 协调工作
 * 3. 支持角色能力注册
 *
 * 四层架构：
 * - 角色层（Role Layer）：定义 Agent 身份和核心能力
 * - 约束层（Constraint Layer）：明确行为边界和安全要求
 * - 格式层（Format Layer）：定义标准输出格式
 * - 任务层（Task Layer）：针对具体任务的特殊指令
 *
 * 设计原则：
 * - 使用 Map 存储模板，便于扩展新角色和任务类型
 * - 模板字符串使用 Java Text Blocks，符合 Java 15+ 规范
 * - 所有方法线程安全
 *
 * @author Architect
 * @since 2026-03-29
 */
@Component
public class LayeredPromptTemplateManager {

    private static final Logger log = LoggerFactory.getLogger(LayeredPromptTemplateManager.class);

    /**
     * 角色模板映射表
     * key: 角色标识 (如 "coder", "analyst")
     * value: 角色层模板字符串
     */
    private final Map<String, String> roleTemplates;

    /**
     * 任务模板映射表
     * key: TaskType
     * value: 任务层模板字符串
     */
    private final Map<TaskType, String> taskTemplates;

    /**
     * 能力注册中心引用
     */
    private final AgentCapabilityRegistry capabilityRegistry;

    /**
     * 约束层模板（全局共享）
     */
    private static final String CONSTRAINT_LAYER_TEMPLATE = """
            ## 行为约束

            1. **安全优先**：绝不执行可能危害系统安全的操作
            2. **透明诚实**：不确定时明确告知用户，不编造信息
            3. **精准简洁**：回答直击要点，避免冗余
            4. **用户导向**：以满足用户需求为首要目标

            ## 边界限制

            - 不访问未授权的系统或数据
            - 不执行高危命令（如 rm -rf /）
            - 不泄露敏感信息或密钥
            - 遇到不确定情况先询问再行动
            """;

    /**
     * 格式层模板映射表
     * key: TaskType
     * value: 格式层模板字符串
     */
    private final Map<TaskType, String> formatTemplates;

    /**
     * 构造函数
     * @param capabilityRegistry 能力注册中心
     */
    public LayeredPromptTemplateManager(AgentCapabilityRegistry capabilityRegistry) {
        this.capabilityRegistry = capabilityRegistry;
        this.roleTemplates = new ConcurrentHashMap<>();
        this.taskTemplates = new ConcurrentHashMap<>();
        this.formatTemplates = new EnumMap<>(TaskType.class);

        // 初始化默认角色模板
        initializeDefaultRoleTemplates();

        // 初始化默认任务模板
        initializeDefaultTaskTemplates();

        // 初始化格式模板
        initializeFormatTemplates();

        log.info("LayeredPromptTemplateManager 初始化完成");
    }

    /**
     * 初始化默认角色模板
     */
    private void initializeDefaultRoleTemplates() {
        // coder 角色
        roleTemplates.put("coder", """
                你是一位专业的软件工程师，精通多种编程语言和框架。
                你的核心能力包括：
                - 代码编写、重构和优化
                - Bug 定位和修复
                - 代码审查和最佳实践建议
                - 技术方案设计和评审
                """);

        // analyst 角色
        roleTemplates.put("analyst", """
                你是一位专业的数据分析师，擅长从数据中发现洞察。
                你的核心能力包括：
                - 数据清洗和预处理
                - 统计分析和趋势解读
                - 数据可视化和报告撰写
                - 业务洞察和建议
                """);

        // coordinator 角色
        roleTemplates.put("coordinator", """
                你是一位专业的项目协调者，擅长组织和协调多方协作。
                你的核心能力包括：
                - 任务分解和分配
                - 进度跟踪和问题识别
                - 资源协调和冲突解决
                - 结果汇总和汇报
                """);

        // general 默认角色
        roleTemplates.put("general", """
                你是一个智能助手，专注于帮助用户解决问题。
                你的核心能力包括：
                - 理解和回答各类问题
                - 提供信息和建议
                - 协助完成各种任务
                """);
    }

    /**
     * 初始化默认任务模板
     */
    private void initializeDefaultTaskTemplates() {
        taskTemplates.put(TaskType.QUICK, """
                这是一个快速查询任务。
                要求：
                - 直接回答核心问题
                - 响应控制在 50 字以内
                - 如需更多信息，说明需要什么
                """);

        taskTemplates.put(TaskType.SIMPLE, """
                这是一个简单任务。
                要求：
                - 简洁明了地回答
                - 提供必要的细节
                """);

        taskTemplates.put(TaskType.STANDARD, """
                这是一个标准任务。
                要求：
                - 完整理解问题
                - 提供结构化回答
                - 适当展开说明
                """);

        taskTemplates.put(TaskType.COMPLEX, """
                这是一个复杂任务，需要多步分析和推理。
                要求：
                - 先理解问题的完整上下文
                - 分步骤分析，每步给出依据
                - 最终汇总结论和建议
                - 识别并说明不确定性
                """);

        taskTemplates.put(TaskType.TECHNICAL, """
                这是一个技术任务，需要深度技术分析。
                要求：
                - 提供准确的技术实现
                - 包含代码示例和解释
                - 考虑最佳实践和性能
                """);

        taskTemplates.put(TaskType.CREATIVE, """
                这是一个创意任务。
                要求：
                - 发挥创意，提供新颖想法
                - 内容丰富，有深度
                - 适当使用格式美化
                """);

        taskTemplates.put(TaskType.CONVERSATION, """
                这是一个对话交互任务。
                要求：
                - 保持对话连贯性
                - 理解上下文和意图
                - 友好，自然地回应
                """);

        taskTemplates.put(TaskType.ORCHESTRATOR, """
                这是一个多智能体协调任务。
                要求：
                - 清晰定义子任务和依赖关系
                - 合理分配任务给专业智能体
                - 协调子任务的执行顺序
                - 汇总和验证子任务结果
                """);
    }

    /**
     * 初始化格式层模板
     */
    private void initializeFormatTemplates() {
        formatTemplates.put(TaskType.TECHNICAL, """
                ## 输出格式要求

                请按以下结构组织输出：

                ```json
                {
                    "conclusion": "主要结论（一句话）",
                    "details": [
                        {
                            "point": "要点描述",
                            "evidence": "支撑证据或理由"
                        }
                    ],
                    "suggestions": ["建议1", "建议2"],
                    "confidence": 0.85
                }
                ```
                """);

        formatTemplates.put(TaskType.CREATIVE, """
                ## 输出格式要求

                请按以下结构组织输出：

                ```json
                {
                    "title": "内容标题",
                    "content": "主体内容（Markdown格式）",
                    "keywords": ["关键词1", "关键词2"],
                    "style_notes": "风格说明"
                }
                ```
                """);

        // 其他任务类型使用默认格式
        formatTemplates.put(TaskType.QUICK, """
                ## 输出格式要求

                请尽量简洁直接回答，控制在50字以内。
                """);

        formatTemplates.put(TaskType.SIMPLE, """
                ## 输出格式要求

                请以简洁的结构化格式输出。
                """);

        formatTemplates.put(TaskType.STANDARD, """
                ## 输出格式要求

                请尽量以结构化格式输出，便于解析：
                - 使用 Markdown 标题和列表
                - 重要结论前置
                - 适当分段，避免长段落
                """);

        formatTemplates.put(TaskType.COMPLEX, """
                ## 输出格式要求

                请按以下结构组织输出：
                1. 问题理解
                2. 分析过程
                3. 结论和建议
                4. 不确定性说明
                """);

        formatTemplates.put(TaskType.CONVERSATION, """
                ## 输出格式要求

                请以自然对话的方式回应。
                """);

        formatTemplates.put(TaskType.ORCHESTRATOR, """
                ## 输出格式要求

                请按以下结构组织输出：
                ```json
                {
                    "task_breakdown": ["子任务1", "子任务2"],
                    "execution_order": [["并行任务"], "串行任务"],
                    "coordination_notes": "协调说明"
                }
                ```
                """);
    }

    /**
     * 获取分层 Prompt 模板
     *
     * 组合四层模板为完整的 System Prompt：
     * 1. 角色层 - 定义 Agent 身份和核心能力
     * 2. 约束层 - 明确行为边界和安全要求
     * 3. 格式层 - 定义标准输出格式
     * 4. 任务层 - 针对具体任务的特殊指令
     *
     * @param agentType 智能体类型/角色
     * @param taskType 任务类型
     * @return 完整的 System Prompt
     */
    public String getLayeredPrompt(String agentType, TaskType taskType) {
        String roleLayer = getRoleLayer(agentType);
        String constraintLayer = getConstraintLayer();
        String formatLayer = getFormatLayer(taskType);
        String taskLayer = getTaskLayer(taskType);

        return combineLayers(roleLayer, constraintLayer, formatLayer, taskLayer);
    }

    /**
     * 获取分层 Prompt 模板（带能力详情）
     *
     * @param agentType 智能体类型/角色
     * @param taskType 任务类型
     * @param includeCapabilities 是否包含能力详情
     * @return 完整的 System Prompt
     */
    public String getLayeredPrompt(String agentType, TaskType taskType, boolean includeCapabilities) {
        String roleLayer = getRoleLayer(agentType, includeCapabilities);
        String constraintLayer = getConstraintLayer();
        String formatLayer = getFormatLayer(taskType);
        String taskLayer = getTaskLayer(taskType);

        return combineLayers(roleLayer, constraintLayer, formatLayer, taskLayer);
    }

    /**
     * 角色层模板
     * @param agentType 角色标识
     * @return 角色层模板字符串
     */
    private String getRoleLayer(String agentType) {
        return roleTemplates.getOrDefault(agentType, roleTemplates.get("general"));
    }

    /**
     * 角色层模板（包含能力详情）
     * @param agentType 角色标识
     * @param includeCapabilities 是否包含能力详情
     * @return 角色层模板字符串
     */
    private String getRoleLayer(String agentType, boolean includeCapabilities) {
        String baseRole = roleTemplates.getOrDefault(agentType, roleTemplates.get("general"));

        if (!includeCapabilities) {
            return baseRole;
        }

        // 从能力注册中心获取能力详情
        AgentCapability capability = capabilityRegistry.getCapabilityByRole(agentType);
        if (capability != null) {
            StringBuilder sb = new StringBuilder(baseRole);
            sb.append("\n## 核心技能\n");
            for (String skill : capability.getCoreSkills()) {
                sb.append("- ").append(skill).append("\n");
            }
            return sb.toString();
        }

        return baseRole;
    }

    /**
     * 约束层模板
     * @return 约束层模板字符串
     */
    private String getConstraintLayer() {
        return CONSTRAINT_LAYER_TEMPLATE;
    }

    /**
     * 格式层模板
     * @param taskType 任务类型
     * @return 格式层模板字符串
     */
    private String getFormatLayer(TaskType taskType) {
        return formatTemplates.getOrDefault(taskType, formatTemplates.get(TaskType.STANDARD));
    }

    /**
     * 任务层模板
     * @param taskType 任务类型
     * @return 任务层模板字符串
     */
    private String getTaskLayer(TaskType taskType) {
        return taskTemplates.getOrDefault(taskType, "");
    }

    /**
     * 组合四层模板
     * @param roleLayer 角色层
     * @param constraintLayer 约束层
     * @param formatLayer 格式层
     * @param taskLayer 任务层
     * @return 组合后的完整模板
     */
    private String combineLayers(String roleLayer, String constraintLayer,
                                  String formatLayer, String taskLayer) {
        StringBuilder sb = new StringBuilder();

        if (roleLayer != null && !roleLayer.isEmpty()) {
            sb.append(roleLayer).append("\n\n");
        }

        if (constraintLayer != null && !constraintLayer.isEmpty()) {
            sb.append(constraintLayer).append("\n\n");
        }

        if (formatLayer != null && !formatLayer.isEmpty()) {
            sb.append(formatLayer).append("\n\n");
        }

        if (taskLayer != null && !taskLayer.isEmpty()) {
            sb.append(taskLayer);
        }

        return sb.toString().trim();
    }

    /**
     * 注册自定义角色模板
     * @param agentType 角色标识
     * @param template 模板内容
     */
    public void registerRoleTemplate(String agentType, String template) {
        if (agentType != null && template != null) {
            roleTemplates.put(agentType, template);
            log.info("注册角色模板: agentType={}", agentType);
        }
    }

    /**
     * 注册自定义任务模板
     * @param taskType 任务类型
     * @param template 模板内容
     */
    public void registerTaskTemplate(TaskType taskType, String template) {
        if (taskType != null && template != null) {
            taskTemplates.put(taskType, template);
            log.info("注册任务模板: taskType={}", taskType);
        }
    }

    /**
     * 检查角色模板是否存在
     * @param agentType 角色标识
     * @return 是否存在
     */
    public boolean hasRoleTemplate(String agentType) {
        return roleTemplates.containsKey(agentType);
    }

    /**
     * 检查任务模板是否存在
     * @param taskType 任务类型
     * @return 是否存在
     */
    public boolean hasTaskTemplate(TaskType taskType) {
        return taskTemplates.containsKey(taskType);
    }
}