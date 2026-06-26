package com.weiransoft.woagent.core.provider.config;

import java.util.Map;

/**
 * 智能体模型配置
 * 定义了智能体使用模型时的配置参数
 */
public class AgentModelConfig {

    /**
     * 供应商名称
     */
    private String providerName;

    /**
     * 模型名称
     */
    private String modelName;

    /**
     * 模型分类（chat, completion, embedding, rerank 等）
     */
    private String category;

    /**
     * 温度参数（0.0-2.0）
     */
    private Double temperature;

    /**
     * 最大生成 token 数
     */
    private Integer maxTokens;

    /**
     * Top-P 采样参数（0.0-1.0）
     */
    private Double topP;

    /**
     * Top-K 采样参数
     */
    private Integer topK;

    /**
     * 频率惩罚参数（-2.0-2.0）
     */
    private Double frequencyPenalty;

    /**
     * 存在惩罚参数（-2.0-2.0）
     */
    private Double presencePenalty;

    /**
     * 是否启用流式输出
     */
    private Boolean stream;

    /**
     * 停止序列
     */
    private String[] stopSequences;

    /**
     * 智能体特定的配置
     */
    private Map<String, Object> agentSpecificConfig;

    /**
     * 构造方法
     */
    public AgentModelConfig() {
    }

    /**
     * 构造方法
     * @param providerName 供应商名称
     * @param modelName 模型名称
     */
    public AgentModelConfig(String providerName, String modelName) {
        this.providerName = providerName;
        this.modelName = modelName;
    }

    /**
     * 获取供应商名称
     * @return 供应商名称
     */
    public String getProviderName() {
        return providerName;
    }

    /**
     * 设置供应商名称
     * @param providerName 供应商名称
     */
    public void setProviderName(String providerName) {
        this.providerName = providerName;
    }

    /**
     * 获取模型名称
     * @return 模型名称
     */
    public String getModelName() {
        return modelName;
    }

    /**
     * 设置模型名称
     * @param modelName 模型名称
     */
    public void setModelName(String modelName) {
        this.modelName = modelName;
    }

    /**
     * 获取模型分类
     * @return 模型分类
     */
    public String getCategory() {
        return category;
    }

    /**
     * 设置模型分类
     * @param category 模型分类
     */
    public void setCategory(String category) {
        this.category = category;
    }

    /**
     * 获取温度参数
     * @return 温度参数
     */
    public Double getTemperature() {
        return temperature;
    }

    /**
     * 设置温度参数
     * @param temperature 温度参数
     */
    public void setTemperature(Double temperature) {
        this.temperature = temperature;
    }

    /**
     * 获取最大生成 token 数
     * @return 最大生成 token 数
     */
    public Integer getMaxTokens() {
        return maxTokens;
    }

    /**
     * 设置最大生成 token 数
     * @param maxTokens 最大生成 token 数
     */
    public void setMaxTokens(Integer maxTokens) {
        this.maxTokens = maxTokens;
    }

    /**
     * 获取 Top-P 采样参数
     * @return Top-P 采样参数
     */
    public Double getTopP() {
        return topP;
    }

    /**
     * 设置 Top-P 采样参数
     * @param topP Top-P 采样参数
     */
    public void setTopP(Double topP) {
        this.topP = topP;
    }

    /**
     * 获取 Top-K 采样参数
     * @return Top-K 采样参数
     */
    public Integer getTopK() {
        return topK;
    }

    /**
     * 设置 Top-K 采样参数
     * @param topK Top-K 采样参数
     */
    public void setTopK(Integer topK) {
        this.topK = topK;
    }

    /**
     * 获取频率惩罚参数
     * @return 频率惩罚参数
     */
    public Double getFrequencyPenalty() {
        return frequencyPenalty;
    }

    /**
     * 设置频率惩罚参数
     * @param frequencyPenalty 频率惩罚参数
     */
    public void setFrequencyPenalty(Double frequencyPenalty) {
        this.frequencyPenalty = frequencyPenalty;
    }

    /**
     * 获取存在惩罚参数
     * @return 存在惩罚参数
     */
    public Double getPresencePenalty() {
        return presencePenalty;
    }

    /**
     * 设置存在惩罚参数
     * @param presencePenalty 存在惩罚参数
     */
    public void setPresencePenalty(Double presencePenalty) {
        this.presencePenalty = presencePenalty;
    }

    /**
     * 获取是否启用流式输出
     * @return 是否启用流式输出
     */
    public Boolean getStream() {
        return stream;
    }

    /**
     * 设置是否启用流式输出
     * @param stream 是否启用流式输出
     */
    public void setStream(Boolean stream) {
        this.stream = stream;
    }

    /**
     * 获取停止序列
     * @return 停止序列
     */
    public String[] getStopSequences() {
        return stopSequences;
    }

    /**
     * 设置停止序列
     * @param stopSequences 停止序列
     */
    public void setStopSequences(String[] stopSequences) {
        this.stopSequences = stopSequences;
    }

    /**
     * 获取智能体特定的配置
     * @return 智能体特定的配置
     */
    public Map<String, Object> getAgentSpecificConfig() {
        return agentSpecificConfig;
    }

    /**
     * 设置智能体特定的配置
     * @param agentSpecificConfig 智能体特定的配置
     */
    public void setAgentSpecificConfig(Map<String, Object> agentSpecificConfig) {
        this.agentSpecificConfig = agentSpecificConfig;
    }
}
