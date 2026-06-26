package com.weiransoft.woagent.core.llm;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * LLM 服务配置属性类
 * 统一管理所有 LLM Provider 的配置参数
 * 
 * 对应配置前缀：woagent.llm
 * 
 * 支持的Provider：
 * - openai
 * - deepseek
 * - aliyun
 * - zhipu
 * - moka
 * - ollama
 * - vllm
 * 
 * 每类Provider包含：
 * - api-key: API密钥
 * - base-url: API基础URL
 * - default-model: 默认模型
 * - enabled: 是否启用
 * 
 * @author woagent
 * @since 2026-05-14
 */
@Component
@ConfigurationProperties(prefix = "woagent.llm")
public class LLMServiceProperties {

    /**
     * 默认服务名称（provider）
     */
    private String defaultProvider = "aliyun";

    /**
     * 默认模型
     */
    private String defaultModel = "";

    /**
     * OpenAI Provider配置
     */
    private ProviderConfig openai = new ProviderConfig();

    /**
     * 阿里云 Provider配置（DashScope）
     */
    private ProviderConfig aliyun = new ProviderConfig();

    /**
     * 智谱AI Provider配置
     */
    private ProviderConfig zhipu = new ProviderConfig();

    /**
     * MokaAI Provider配置
     */
    private MokaProviderConfig moka = new MokaProviderConfig();

    /**
    * Ollama Provider配置
    */
    private ProviderConfig ollama = new ProviderConfig();

    /**
     * DeepSeek Provider配置
     */
    private ProviderConfig deepseek = new ProviderConfig();

    /**
     * VLLM Provider配置（本地部署的模型服务）
     */
    private ProviderConfig vllm = new ProviderConfig();

    /**
     * 支持的其他Provider配置列表
     */
    private List<ProviderConfig> customProviders = new ArrayList<>();

    // ==================== Getters and Setters ====================

    public String getDefaultProvider() {
        return defaultProvider;
    }

    public void setDefaultProvider(String defaultProvider) {
        this.defaultProvider = defaultProvider;
    }

    public String getDefaultModel() {
        return defaultModel;
    }

    public void setDefaultModel(String defaultModel) {
        this.defaultModel = defaultModel;
    }

    public ProviderConfig getOpenai() {
        return openai;
    }

    public void setOpenai(ProviderConfig openai) {
        this.openai = openai;
    }

    public ProviderConfig getAliyun() {
        return aliyun;
    }

    public void setAliyun(ProviderConfig aliyun) {
        this.aliyun = aliyun;
    }

    public ProviderConfig getZhipu() {
        return zhipu;
    }

    public void setZhipu(ProviderConfig zhipu) {
        this.zhipu = zhipu;
    }

    public MokaProviderConfig getMoka() {
        return moka;
    }

    public void setMoka(MokaProviderConfig moka) {
        this.moka = moka;
    }

    public ProviderConfig getOllama() {
        return ollama;
    }

    public void setOllama(ProviderConfig ollama) {
        this.ollama = ollama;
    }

    public ProviderConfig getDeepseek() {
        return deepseek;
    }

    public void setDeepseek(ProviderConfig deepseek) {
        this.deepseek = deepseek;
    }

    public ProviderConfig getVllm() {
        return vllm;
    }

    public void setVllm(ProviderConfig vllm) {
        this.vllm = vllm;
    }

    public List<ProviderConfig> getCustomProviders() {
        return customProviders;
    }

    public void setCustomProviders(List<ProviderConfig> customProviders) {
        this.customProviders = customProviders;
    }

    /**
     * 通用Provider配置类
     * 包含API密钥、基础URL、默认模型和启用状态
     */
    public static class ProviderConfig {

        /**
         * API密钥
         */
        private String apiKey = "";

        /**
         * API基础URL
         */
        private String baseUrl = "";

        /**
         * 默认模型名称
         */
        private String defaultModel = "";

        /**
         * 是否启用
         */
        private boolean enabled = true;

        // ==================== Getters and Setters ====================

        public String getApiKey() {
            return apiKey;
        }

        public void setApiKey(String apiKey) {
            this.apiKey = apiKey;
        }

        public String getBaseUrl() {
            return baseUrl;
        }

        public void setBaseUrl(String baseUrl) {
            this.baseUrl = baseUrl;
        }

        public String getDefaultModel() {
            return defaultModel;
        }

        public void setDefaultModel(String defaultModel) {
            this.defaultModel = defaultModel;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
    }

    /**
     * MokaAI Provider配置类
     * 相比通用Provider配置，额外支持多API Key和模型列表
     */
    public static class MokaProviderConfig extends ProviderConfig {

        /**
         * API密钥列表（逗号分隔）
         * 用于多Key轮询
         */
        private String apiKeys = "";

        /**
         * 支持的模型列表（逗号分隔）
         */
        private String models = "";

        // ==================== Getters and Setters ====================

        public String getApiKeys() {
            return apiKeys;
        }

        public void setApiKeys(String apiKeys) {
            this.apiKeys = apiKeys;
        }

        public String getModels() {
            return models;
        }

        public void setModels(String models) {
            this.models = models;
        }
    }
}
