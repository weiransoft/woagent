package com.weiransoft.woagent.core.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Optional;

/**
 * WoAgent 智能体配置
 * 用于读取和管理 application.yml 中的智能体配置
 */
@ConfigurationProperties(prefix = "woagent.agents")
@Component
public class WoAgentAgentsConfig {

    /**
     * 智能体配置映射
     * key: 智能体标识符
     * value: 智能体配置
     */
    private Map<String, AgentConfig> agents;

    /**
     * 获取智能体配置映射
     * @return 智能体配置映射
     */
    public Map<String, AgentConfig> getAgents() {
        return agents;
    }

    /**
     * 设置智能体配置映射
     * @param agents 智能体配置映射
     */
    public void setAgents(Map<String, AgentConfig> agents) {
        this.agents = agents;
    }

    /**
     * 获取默认智能体配置
     * @return 默认智能体配置
     */
    public Optional<AgentConfig> getDefaultAgent() {
        return Optional.ofNullable(agents != null ? agents.get("default") : null);
    }

    /**
     * 获取指定智能体配置
     * @param agentId 智能体标识符
     * @return 智能体配置
     */
    public Optional<AgentConfig> getAgent(String agentId) {
        return Optional.ofNullable(agents != null ? agents.get(agentId) : null);
    }

    /**
     * 智能体配置
     */
    public static class AgentConfig {

        /**
         * 智能体名称
         */
        private String name;

        /**
         * 智能体描述
         */
        private String description;

        /**
         * 智能体灵魂配置
         */
        private SoulConfig soul;

        /**
         * 智能体提示词配置
         */
        private PromptConfig prompt;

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
         * 获取智能体灵魂配置
         * @return 智能体灵魂配置
         */
        public SoulConfig getSoul() {
            return soul;
        }

        /**
         * 设置智能体灵魂配置
         * @param soul 智能体灵魂配置
         */
        public void setSoul(SoulConfig soul) {
            this.soul = soul;
        }

        /**
         * 获取智能体提示词配置
         * @return 智能体提示词配置
         */
        public PromptConfig getPrompt() {
            return prompt;
        }

        /**
         * 设置智能体提示词配置
         * @param prompt 智能体提示词配置
         */
        public void setPrompt(PromptConfig prompt) {
            this.prompt = prompt;
        }
    }

    /**
     * 智能体灵魂配置
     */
    public static class SoulConfig {

        /**
         * 智能体个性
         */
        private String personality;

        /**
         * 智能体价值观
         */
        private String values;

        /**
         * 智能体语调
         */
        private String tone;

        /**
         * 获取智能体个性
         * @return 智能体个性
         */
        public String getPersonality() {
            return personality;
        }

        /**
         * 设置智能体个性
         * @param personality 智能体个性
         */
        public void setPersonality(String personality) {
            this.personality = personality;
        }

        /**
         * 获取智能体价值观
         * @return 智能体价值观
         */
        public String getValues() {
            return values;
        }

        /**
         * 设置智能体价值观
         * @param values 智能体价值观
         */
        public void setValues(String values) {
            this.values = values;
        }

        /**
         * 获取智能体语调
         * @return 智能体语调
         */
        public String getTone() {
            return tone;
        }

        /**
         * 设置智能体语调
         * @param tone 智能体语调
         */
        public void setTone(String tone) {
            this.tone = tone;
        }
    }

    /**
     * 智能体提示词配置
     */
    public static class PromptConfig {

        /**
         * 系统提示词
         */
        private String system;

        /**
         * 用户提示词模板
         */
        private String user;

        /**
         * 获取系统提示词
         * @return 系统提示词
         */
        public String getSystem() {
            return system;
        }

        /**
         * 设置系统提示词
         * @param system 系统提示词
         */
        public void setSystem(String system) {
            this.system = system;
        }

        /**
         * 获取用户提示词模板
         * @return 用户提示词模板
         */
        public String getUser() {
            return user;
        }

        /**
         * 设置用户提示词模板
         * @param user 用户提示词模板
         */
        public void setUser(String user) {
            this.user = user;
        }
    }
}