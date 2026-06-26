package com.weiransoft.woagent.business.template;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 智能体模板配置属性
 * 用于配置智能体模板相关的属性
 */
@Component
@ConfigurationProperties(prefix = "woagent.agent.template")
public class AgentTemplateProperties {

    /**
     * 模板配置映射
     */
    private Map<String, TemplateConfig> templates;

    /**
     * 获取模板配置映射
     * @return 模板配置映射
     */
    public Map<String, TemplateConfig> getTemplates() {
        return templates;
    }

    /**
     * 设置模板配置映射
     * @param templates 模板配置映射
     */
    public void setTemplates(Map<String, TemplateConfig> templates) {
        this.templates = templates;
    }

    /**
         * 模板配置类
         */
        public static class TemplateConfig {
            private String name;
            private String description;
            private String prompt;
            private Map<String, String> parameters;
            private String type;
            private String role;
            private List<String> capabilities;
            private List<String> availableTools;
            private List<String> constraints;
            private String systemPrompt;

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
             * 获取模板提示词
             * @return 模板提示词
             */
            public String getPrompt() {
                return prompt;
            }

            /**
             * 设置模板提示词
             * @param prompt 模板提示词
             */
            public void setPrompt(String prompt) {
                this.prompt = prompt;
            }

            /**
             * 获取模板参数
             * @return 模板参数
             */
            public Map<String, String> getParameters() {
                return parameters;
            }

            /**
             * 设置模板参数
             * @param parameters 模板参数
             */
            public void setParameters(Map<String, String> parameters) {
                this.parameters = parameters;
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
             * 获取模板能力
             * @return 模板能力
             */
            public List<String> getCapabilities() {
                return capabilities;
            }

            /**
             * 设置模板能力
             * @param capabilities 模板能力
             */
            public void setCapabilities(List<String> capabilities) {
                this.capabilities = capabilities;
            }

            /**
             * 获取可用工具
             * @return 可用工具
             */
            public List<String> getAvailableTools() {
                return availableTools;
            }

            /**
             * 设置可用工具
             * @param availableTools 可用工具
             */
            public void setAvailableTools(List<String> availableTools) {
                this.availableTools = availableTools;
            }

            /**
             * 获取约束条件
             * @return 约束条件
             */
            public List<String> getConstraints() {
                return constraints;
            }

            /**
             * 设置约束条件
             * @param constraints 约束条件
             */
            public void setConstraints(List<String> constraints) {
                this.constraints = constraints;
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
        }
}
