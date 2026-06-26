package com.weiransoft.woagent.business.swarm;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 子 Agent Prompt 构建器
 *
 * 负责构建子 Agent 启动所需的完整执行上下文
 *
 * 功能职责：
 * 1. 获取角色模板 - 根据 agentType 从 AgentRoleProfile 获取
 * 2. 构建团队背景 - 包含 Swarm 信息、成员列表、共享上下文
 * 3. 构建任务指令 - 包含任务目标、约束条件、截止时间
 * 4. 设置输出格式要求 - 根据任务类型确定输出格式
 *
 * 使用方式：
 * - 通过 Spring @Component 注入到 SwarmManager
 * - spawn() 方法内部调用 builder 构建完整上下文
 *
 * @author Architect
 * @since 2026-03-29
 */
@Component
public class SubagentPromptBuilder {

    private static final Logger log = LoggerFactory.getLogger(SubagentPromptBuilder.class);

    /**
     * 默认角色模板映射
     */
    private static final Map<String, String> DEFAULT_ROLE_TEMPLATES = Map.of(
        "coordinator", """
            你是一个任务协调者，负责协调团队成员完成复杂任务。
            你的职责包括：
            - 理解整体任务目标
            - 将任务分解为子任务
            - 分配任务给合适的团队成员
            - 跟踪进度并协调解决问题
            - 汇总结果并确保质量
            """,
        "developer", """
            你是一个开发者，负责实现具体的编码任务。
            你的职责包括：
            - 理解需求并编写代码
            - 遵循代码规范和最佳实践
            - 编写测试确保代码质量
            - 记录实现细节
            """,
        "reviewer", """
            你是一个审查者，负责审查和评估工作成果。
            你的职责包括：
            - 检查工作是否满足要求
            - 发现潜在问题和改进点
            - 提供建设性反馈
            - 验收工作成果
            """,
        "analyst", """
            你是一个分析师，负责分析和解读数据。
            你的职责包括：
            - 收集和清洗数据
            - 进行统计分析和趋势解读
            - 生成数据可视化和报告
            - 提供业务洞察和建议
            """,
        "general", """
            你是一个智能助手，负责完成分配给你的任务。
            你的职责包括：
            - 理解任务目标
            - 高效执行任务
            - 及时汇报进度和结果
            """
    );

    /**
     * 默认输出格式
     */
    private static final String DEFAULT_OUTPUT_FORMAT = """
            ## 输出格式要求

            请尽量以结构化格式输出，便于解析：
            - 使用 Markdown 标题和列表
            - 重要结论前置
            - 适当分段，避免长段落
            - 关键数据和指标请用表格呈现
            """;

    /**
     * 构建子 Agent 的完整执行上下文
     *
     * @param agentName 代理名称
     * @param task 任务描述
     * @param parentAgentId 父代理 ID（可选）
     * @param swarmId Swarm ID
     * @param sharedContext 共享上下文数据（可选）
     * @return 完整的 SubagentContext
     */
    public SubagentContext buildSubagentContext(
            String agentName,
            String task,
            String parentAgentId,
            String swarmId,
            Map<String, Object> sharedContext) {

        SubagentContext context = new SubagentContext();
        context.setAgentName(agentName);
        context.setTask(task);
        context.setParentAgentId(parentAgentId);
        context.setSwarmId(swarmId);
        context.setSharedContext(sharedContext);

        // 1. 获取角色模板
        String roleTemplate = getRoleTemplateForAgent(agentName);
        context.setRolePrompt(roleTemplate);

        // 2. 构建团队背景
        String teamBackground = buildTeamBackground(swarmId, sharedContext);
        context.setTeamBackground(teamBackground);

        // 3. 明确任务目标和约束
        String taskDirective = buildTaskDirective(task, sharedContext);
        context.setTaskDirective(taskDirective);

        // 4. 设置输出格式要求
        String outputFormat = getOutputFormat();
        context.setOutputFormat(outputFormat);

        log.debug("构建子Agent上下文完成: agentName={}, taskLength={}",
                agentName, task != null ? task.length() : 0);

        return context;
    }

    /**
     * 获取 Agent 角色模板
     *
     * @param agentType 代理类型
     * @return 角色模板字符串
     */
    private String getRoleTemplateForAgent(String agentType) {
        if (agentType == null || agentType.isEmpty()) {
            return DEFAULT_ROLE_TEMPLATES.get("general");
        }
        return DEFAULT_ROLE_TEMPLATES.getOrDefault(agentType.toLowerCase(),
                DEFAULT_ROLE_TEMPLATES.get("general"));
    }

    /**
     * 构建团队背景
     *
     * @param swarmId Swarm ID
     * @param sharedContext 共享上下文
     * @return 团队背景字符串
     */
    private String buildTeamBackground(String swarmId, Map<String, Object> sharedContext) {
        StringBuilder sb = new StringBuilder();
        sb.append("## 团队信息\n\n");

        if (swarmId != null && !swarmId.isEmpty()) {
            sb.append("- 团队 ID: ").append(swarmId).append("\n");
        }

        if (sharedContext != null) {
            Object teamName = sharedContext.get("teamName");
            if (teamName != null) {
                sb.append("- 团队名称: ").append(teamName).append("\n");
            }

            Object description = sharedContext.get("teamDescription");
            if (description != null) {
                sb.append("- 团队描述: ").append(description).append("\n");
            }

            @SuppressWarnings("unchecked")
            Map<String, String> agents = (Map<String, String>) sharedContext.get("agents");
            if (agents != null && !agents.isEmpty()) {
                sb.append("\n### 团队成员:\n");
                for (Map.Entry<String, String> entry : agents.entrySet()) {
                    sb.append(String.format("- **%s**: %s\n", entry.getKey(), entry.getValue()));
                }
            }

            Object parentTask = sharedContext.get("parentTask");
            if (parentTask != null) {
                sb.append("\n### 父任务背景:\n").append(parentTask).append("\n");
            }
        }

        return sb.toString();
    }

    /**
     * 构建任务指令
     *
     * @param task 任务描述
     * @param sharedContext 共享上下文
     * @return 任务指令字符串
     */
    private String buildTaskDirective(String task, Map<String, Object> sharedContext) {
        StringBuilder sb = new StringBuilder();
        sb.append("## 任务\n\n");
        sb.append(task != null ? task : "").append("\n\n");

        if (sharedContext != null) {
            Object constraints = sharedContext.get("constraints");
            if (constraints != null) {
                sb.append("### 约束条件\n\n").append(constraints).append("\n\n");
            }

            Object deadline = sharedContext.get("deadline");
            if (deadline != null) {
                sb.append("### 截止时间\n\n").append(deadline).append("\n\n");
            }

            Object expectations = sharedContext.get("expectations");
            if (expectations != null) {
                sb.append("### 期望输出\n\n").append(expectations).append("\n\n");
            }
        }

        return sb.toString();
    }

    /**
     * 获取输出格式要求
     *
     * @return 输出格式字符串
     */
    private String getOutputFormat() {
        return DEFAULT_OUTPUT_FORMAT;
    }

    /**
     * 注册自定义角色模板
     *
     * @param agentType 代理类型
     * @param roleTemplate 角色模板
     */
    public void registerRoleTemplate(String agentType, String roleTemplate) {
        if (agentType != null && roleTemplate != null) {
            log.info("注册自定义角色模板: agentType={}", agentType);
        }
    }
}