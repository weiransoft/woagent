package com.weiransoft.woagent.business.swarm;

import java.util.Map;

/**
 * 子 Agent 执行上下文
 *
 * 包含子 Agent 启动所需的完整执行上下文信息，用于在 spawn() 时传递给子 Agent。
 *
 * 设计要点：
 * - agentName: 子代理名称
 * - task: 原始任务描述
 * - parentAgentId: 父代理 ID
 * - rolePrompt: 角色模板（从 AgentRoleProfile 获取）
 * - teamBackground: 团队背景（Swarm 信息、成员列表）
 * - taskDirective: 任务指令（任务目标 + 约束条件）
 * - outputFormat: 输出格式要求
 * - sharedContext: 共享上下文数据（约束、截止时间等）
 *
 * @author Architect
 * @since 2026-03-29
 */
public class SubagentContext {

    /**
     * 子代理名称
     */
    private String agentName;

    /**
     * 原始任务描述
     */
    private String task;

    /**
     * 父代理 ID
     */
    private String parentAgentId;

    /**
     * Swarm ID（用于获取团队上下文）
     */
    private String swarmId;

    /**
     * 角色模板
     */
    private String rolePrompt;

    /**
     * 团队背景
     */
    private String teamBackground;

    /**
     * 任务指令
     */
    private String taskDirective;

    /**
     * 输出格式要求
     */
    private String outputFormat;

    /**
     * 共享上下文数据
     */
    private Map<String, Object> sharedContext;

    /**
     * 无参构造函数
     */
    public SubagentContext() {
    }

    /**
     * 全参数构造函数
     */
    public SubagentContext(String agentName, String task, String parentAgentId,
                           String swarmId, String rolePrompt, String teamBackground,
                           String taskDirective, String outputFormat,
                           Map<String, Object> sharedContext) {
        this.agentName = agentName;
        this.task = task;
        this.parentAgentId = parentAgentId;
        this.swarmId = swarmId;
        this.rolePrompt = rolePrompt;
        this.teamBackground = teamBackground;
        this.taskDirective = taskDirective;
        this.outputFormat = outputFormat;
        this.sharedContext = sharedContext;
    }

    // ==================== 基础属性 Getter/Setter ====================

    public String getAgentName() {
        return agentName;
    }

    public void setAgentName(String agentName) {
        this.agentName = agentName;
    }

    public String getTask() {
        return task;
    }

    public void setTask(String task) {
        this.task = task;
    }

    public String getParentAgentId() {
        return parentAgentId;
    }

    public void setParentAgentId(String parentAgentId) {
        this.parentAgentId = parentAgentId;
    }

    public String getSwarmId() {
        return swarmId;
    }

    public void setSwarmId(String swarmId) {
        this.swarmId = swarmId;
    }

    // ==================== 上下文内容 Getter/Setter ====================

    public String getRolePrompt() {
        return rolePrompt;
    }

    public void setRolePrompt(String rolePrompt) {
        this.rolePrompt = rolePrompt;
    }

    public String getTeamBackground() {
        return teamBackground;
    }

    public void setTeamBackground(String teamBackground) {
        this.teamBackground = teamBackground;
    }

    public String getTaskDirective() {
        return taskDirective;
    }

    public void setTaskDirective(String taskDirective) {
        this.taskDirective = taskDirective;
    }

    public String getOutputFormat() {
        return outputFormat;
    }

    public void setOutputFormat(String outputFormat) {
        this.outputFormat = outputFormat;
    }

    public Map<String, Object> getSharedContext() {
        return sharedContext;
    }

    public void setSharedContext(Map<String, Object> sharedContext) {
        this.sharedContext = sharedContext;
    }

    // ==================== 合成方法 ====================

    /**
     * 合成完整的 System Prompt
     *
     * 将各部分上下文组合成完整的 System Prompt 供子 Agent 使用
     *
     * @return 完整的 System Prompt
     */
    public String synthesizeSystemPrompt() {
        StringBuilder sb = new StringBuilder();

        // 1. 角色层
        if (rolePrompt != null && !rolePrompt.isEmpty()) {
            sb.append(rolePrompt).append("\n\n");
        }

        // 2. 团队背景
        if (teamBackground != null && !teamBackground.isEmpty()) {
            sb.append(teamBackground).append("\n\n");
        }

        // 3. 任务指令
        if (taskDirective != null && !taskDirective.isEmpty()) {
            sb.append(taskDirective).append("\n\n");
        }

        // 4. 输出格式
        if (outputFormat != null && !outputFormat.isEmpty()) {
            sb.append(outputFormat);
        }

        return sb.toString().trim();
    }

    /**
     * 构建简单的 System Prompt（兼容旧版行为）
     *
     * @return 简化的 System Prompt
     */
    public String buildSimplePrompt() {
        return String.format("你是一个名为 %s 的智能体，请执行以下任务：\n\n%s",
                agentName != null ? agentName : "助手",
                task != null ? task : "");
    }

    /**
     * 检查上下文是否完整
     *
     * @return 是否包含完整的上下文信息
     */
    public boolean isComplete() {
        return agentName != null && !agentName.isEmpty()
                && task != null && !task.isEmpty()
                && rolePrompt != null && !rolePrompt.isEmpty();
    }

    @Override
    public String toString() {
        return "SubagentContext{" +
                "agentName='" + agentName + '\'' +
                ", task='" + (task != null && task.length() > 50
                    ? task.substring(0, 50) + "..." : task) + '\'' +
                ", parentAgentId='" + parentAgentId + '\'' +
                ", swarmId='" + swarmId + '\'' +
                ", hasRolePrompt=" + (rolePrompt != null && !rolePrompt.isEmpty()) +
                ", hasTeamBackground=" + (teamBackground != null && !teamBackground.isEmpty()) +
                ", hasTaskDirective=" + (taskDirective != null && !taskDirective.isEmpty()) +
                ", hasOutputFormat=" + (outputFormat != null && !outputFormat.isEmpty()) +
                '}';
    }

    /**
     * SubagentContext 构建器
     */
    public static class Builder {
        private final SubagentContext context = new SubagentContext();

        public Builder agentName(String agentName) {
            context.setAgentName(agentName);
            return this;
        }

        public Builder task(String task) {
            context.setTask(task);
            return this;
        }

        public Builder parentAgentId(String parentAgentId) {
            context.setParentAgentId(parentAgentId);
            return this;
        }

        public Builder swarmId(String swarmId) {
            context.setSwarmId(swarmId);
            return this;
        }

        public Builder rolePrompt(String rolePrompt) {
            context.setRolePrompt(rolePrompt);
            return this;
        }

        public Builder teamBackground(String teamBackground) {
            context.setTeamBackground(teamBackground);
            return this;
        }

        public Builder taskDirective(String taskDirective) {
            context.setTaskDirective(taskDirective);
            return this;
        }

        public Builder outputFormat(String outputFormat) {
            context.setOutputFormat(outputFormat);
            return this;
        }

        public Builder sharedContext(Map<String, Object> sharedContext) {
            context.setSharedContext(sharedContext);
            return this;
        }

        public SubagentContext build() {
            return context;
        }
    }

    /**
     * 创建 Builder 实例
     */
    public static Builder builder() {
        return new Builder();
    }
}