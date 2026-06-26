package com.weiransoft.woagent.business.template;

import java.util.List;
import java.util.Map;

/**
 * WoAgent 智能体模板
 * 定义智能体的标准结构和 prompt 格式
 */
public class AgentTemplate {

    /**
     * 智能体ID
     */
    private String agentId;

    /**
     * 智能体名称
     */
    private String name;

    /**
     * 智能体类型
     */
    private String type;

    /**
     * 智能体角色
     */
    private String role;

    /**
     * 智能体描述
     */
    private String description;

    /**
     * 能力列表
     */
    private List<String> capabilities;

    /**
     * 系统提示词
     */
    private String systemPrompt;

    /**
     * 可用工具列表
     */
    private List<String> availableTools;

    /**
     * 配置参数
     */
    private Map<String, Object> configuration;

    /**
     * 行为约束
     */
    private List<String> constraints;

    /**
     * 示例对话
     */
    private List<ExampleDialogue> exampleDialogues;

    /**
     * 获取智能体ID
     * @return 智能体ID
     */
    public String getAgentId() {
        return agentId;
    }

    /**
     * 设置智能体ID
     * @param agentId 智能体ID
     */
    public void setAgentId(String agentId) {
        this.agentId = agentId;
    }

    /**
     * 获取智能体名称
     * @return 智能体名称
     */
    public String getName() {
        return name;
    }

    /**
     * 设置智能体名称
     * @param name 智能体名称
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * 获取智能体类型
     * @return 智能体类型
     */
    public String getType() {
        return type;
    }

    /**
     * 设置智能体类型
     * @param type 智能体类型
     */
    public void setType(String type) {
        this.type = type;
    }

    /**
     * 获取智能体角色
     * @return 智能体角色
     */
    public String getRole() {
        return role;
    }

    /**
     * 设置智能体角色
     * @param role 智能体角色
     */
    public void setRole(String role) {
        this.role = role;
    }

    /**
     * 获取智能体描述
     * @return 智能体描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置智能体描述
     * @param description 智能体描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取能力列表
     * @return 能力列表
     */
    public List<String> getCapabilities() {
        return capabilities;
    }

    /**
     * 设置能力列表
     * @param capabilities 能力列表
     */
    public void setCapabilities(List<String> capabilities) {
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
    public List<String> getAvailableTools() {
        return availableTools;
    }

    /**
     * 设置可用工具列表
     * @param availableTools 可用工具列表
     */
    public void setAvailableTools(List<String> availableTools) {
        this.availableTools = availableTools;
    }

    /**
     * 获取配置参数
     * @return 配置参数
     */
    public Map<String, Object> getConfiguration() {
        return configuration;
    }

    /**
     * 设置配置参数
     * @param configuration 配置参数
     */
    public void setConfiguration(Map<String, Object> configuration) {
        this.configuration = configuration;
    }

    /**
     * 获取行为约束
     * @return 行为约束
     */
    public List<String> getConstraints() {
        return constraints;
    }

    /**
     * 设置行为约束
     * @param constraints 行为约束
     */
    public void setConstraints(List<String> constraints) {
        this.constraints = constraints;
    }

    /**
     * 获取示例对话
     * @return 示例对话
     */
    public List<ExampleDialogue> getExampleDialogues() {
        return exampleDialogues;
    }

    /**
     * 设置示例对话
     * @param exampleDialogues 示例对话
     */
    public void setExampleDialogues(List<ExampleDialogue> exampleDialogues) {
        this.exampleDialogues = exampleDialogues;
    }

    /**
     * 示例对话
     */
    public static class ExampleDialogue {
        /**
         * 用户输入
         */
        private String user;

        /**
         * 智能体响应
         */
        private String assistant;

        /**
         * 获取用户输入
         * @return 用户输入
         */
        public String getUser() {
            return user;
        }

        /**
         * 设置用户输入
         * @param user 用户输入
         */
        public void setUser(String user) {
            this.user = user;
        }

        /**
         * 获取智能体响应
         * @return 智能体响应
         */
        public String getAssistant() {
            return assistant;
        }

        /**
         * 设置智能体响应
         * @param assistant 智能体响应
         */
        public void setAssistant(String assistant) {
            this.assistant = assistant;
        }
    }
}
