package com.weiransoft.woagent.core.config;

import com.weiransoft.woagent.core.entity.TeamMemberConfig;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * WoAgent LLM 配置
 */
@Component
@ConfigurationProperties(prefix = "woagent.llm")
public class WoAgentLLMProperties {

    /**
     * 默认模型供应商
     */
    private String defaultProvider = "glm";

    /**
     * 默认模型
     */
    private String defaultModel = "glm-5";

    /**
     * 默认温度参数
     */
    private double defaultTemperature = 0.7;

    /**
     * 模型路由规则
     */
    private List<ModelRouteConfig> modelRoutes = List.of();

    /**
     * 模型供应商配置
     */
    private Map<String, ProviderConfig> providers = Map.of();

    /**
     * 模型服务对接方式配置
     */
    private Map<String, ConnectorConfig> connectors = Map.of();

    /**
     * 团队成员配置
     * 用于配置每个团队成员的模型供应商和模型
     */
    private List<TeamMemberConfig> teamMembers = List.of();

    /**
     * 获取默认模型供应商
     * @return 默认模型供应商
     */
    public String getDefaultProvider() {
        return defaultProvider;
    }

    /**
     * 设置默认模型供应商
     * @param defaultProvider 默认模型供应商
     */
    public void setDefaultProvider(String defaultProvider) {
        this.defaultProvider = defaultProvider;
    }

    /**
     * 获取默认模型
     * @return 默认模型
     */
    public String getDefaultModel() {
        return defaultModel;
    }

    /**
     * 设置默认模型
     * @param defaultModel 默认模型
     */
    public void setDefaultModel(String defaultModel) {
        this.defaultModel = defaultModel;
    }

    /**
     * 获取默认温度参数
     * @return 默认温度参数
     */
    public double getDefaultTemperature() {
        return defaultTemperature;
    }

    /**
     * 设置默认温度参数
     * @param defaultTemperature 默认温度参数
     */
    public void setDefaultTemperature(double defaultTemperature) {
        this.defaultTemperature = defaultTemperature;
    }

    /**
     * 获取模型路由规则
     * @return 模型路由规则
     */
    public List<ModelRouteConfig> getModelRoutes() {
        return modelRoutes;
    }

    /**
     * 设置模型路由规则
     * @param modelRoutes 模型路由规则
     */
    public void setModelRoutes(List<ModelRouteConfig> modelRoutes) {
        this.modelRoutes = modelRoutes;
    }

    /**
     * 获取模型供应商配置
     * @return 模型供应商配置
     */
    public Map<String, ProviderConfig> getProviders() {
        return providers;
    }

    /**
     * 设置模型供应商配置
     * @param providers 模型供应商配置
     */
    public void setProviders(Map<String, ProviderConfig> providers) {
        this.providers = providers;
    }

    /**
     * 获取模型服务对接方式配置
     * @return 模型服务对接方式配置
     */
    public Map<String, ConnectorConfig> getConnectors() {
        return connectors;
    }

    /**
     * 设置模型服务对接方式配置
     * @param connectors 模型服务对接方式配置
     */
    public void setConnectors(Map<String, ConnectorConfig> connectors) {
        this.connectors = connectors;
    }

    /**
     * 模型路由配置
     */
    public static class ModelRouteConfig {

        /**
         * 任务提示
         */
        private String taskPrompt;

        /**
         * 模型供应商
         */
        private String provider;

        /**
         * 模型
         */
        private String model;

        /**
         * 获取任务提示
         * @return 任务提示
         */
        public String getTaskPrompt() {
            return taskPrompt;
        }

        /**
         * 设置任务提示
         * @param taskPrompt 任务提示
         */
        public void setTaskPrompt(String taskPrompt) {
            this.taskPrompt = taskPrompt;
        }

        /**
         * 获取模型供应商
         * @return 模型供应商
         */
        public String getProvider() {
            return provider;
        }

        /**
         * 设置模型供应商
         * @param provider 模型供应商
         */
        public void setProvider(String provider) {
            this.provider = provider;
        }

        /**
         * 获取模型
         * @return 模型
         */
        public String getModel() {
            return model;
        }

        /**
         * 设置模型
         * @param model 模型
         */
        public void setModel(String model) {
            this.model = model;
        }
    }

    /**
     * 模型供应商配置
     */
    public static class ProviderConfig {

        /**
         * 是否启用
         */
        private boolean enabled = false;

        /**
         * API 密钥
         */
        private String apiKey = "";

        /**
         * 基础 URL
         */
        private String baseUrl = "";

        /**
         * 模型服务对接方式
         */
        private String connector = "openai";

        /**
         * 获取是否启用
         * @return 是否启用
         */
        public boolean isEnabled() {
            return enabled;
        }

        /**
         * 设置是否启用
         * @param enabled 是否启用
         */
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        /**
         * 获取 API 密钥
         * @return API 密钥
         */
        public String getApiKey() {
            return apiKey;
        }

        /**
         * 设置 API 密钥
         * @param apiKey API 密钥
         */
        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        /**
         * 获取基础 URL
         * @return 基础 URL
         */
        public String getBaseUrl() {
            return baseUrl;
        }

        /**
         * 设置基础 URL
         * @param baseUrl 基础 URL
         */
        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        /**
         * 获取模型服务对接方式
         * @return 模型服务对接方式
         */
        public String getConnector() {
            return connector;
        }

        /**
         * 设置模型服务对接方式
         * @param connector 模型服务对接方式
         */
        public void setConnector(String connector) {
            this.connector = connector;
        }
    }

    /**
     * 模型服务对接方式配置
     */
    public static class ConnectorConfig {

        /**
         * 是否启用
         */
        private boolean enabled = false;

        /**
         * 基础 URL
         */
        private String baseUrl = "";

        /**
         * 获取是否启用
         * @return 是否启用
         */
        public boolean isEnabled() {
            return enabled;
        }

        /**
         * 设置是否启用
         * @param enabled 是否启用
         */
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }

        /**
         * 获取基础 URL
         * @return 基础 URL
         */
        public String getBaseUrl() {
            return baseUrl;
        }

        /**
         * 设置基础 URL
         * @param baseUrl 基础 URL
         */
        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }
    }
}
