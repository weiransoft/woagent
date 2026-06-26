package com.weiransoft.woagent.core.provider;

import java.util.Map;

/**
 * 模型信息
 * 包含模型的详细信息，用于智能体选择和使用
 */
public class ModelInfo {

    private String modelName;
    private String modelVersion;
    private String modelType;
    private String description;
    private Map<String, Object> capabilities;
    private Map<String, Object> parameters;
    
    /**
     * 最大上下文长度（token 数）
     */
    private Integer maxContextLength;
    
    /**
     * 最大输入长度（token 数）
     */
    private Integer maxInputLength;
    
    /**
     * 最大输出长度（token 数）
     */
    private Integer maxOutputLength;
    
    /**
     * 是否支持流式输出
     */
    private Boolean supportsStreaming;
    
    /**
     * 支持的输入类型（text, image, audio, video 等）
     */
    private String inputType;
    
    /**
     * 支持的输出格式（json, text, structured 等）
     */
    private String outputFormat;
    
    /**
     * 价格信息（每 1K tokens 的价格）
     */
    private Map<String, Object> pricing;
    
    /**
     * 是否为默认模型
     */
    private Boolean isDefault;
    
    /**
     * 模型分类（chat, completion, embedding, rerank 等）
     */
    private String category;
    
    /**
     * 供应商特定的配置
     */
    private Map<String, Object> providerConfig;

    /**
     * 构造方法
     */
    public ModelInfo() {
    }

    /**
     * 构造方法
     * @param modelName 模型名称
     * @param modelType 模型类型
     */
    public ModelInfo(String modelName, String modelType) {
        this.modelName = modelName;
        this.modelType = modelType;
    }

    /**
     * 构造方法
     * @param modelName 模型名称
     * @param modelVersion 模型版本
     * @param modelType 模型类型
     * @param description 描述
     */
    public ModelInfo(String modelName, String modelVersion, String modelType, String description) {
        this.modelName = modelName;
        this.modelVersion = modelVersion;
        this.modelType = modelType;
        this.description = description;
    }

    /**
     * 构造方法（完整版）
     * @param modelName 模型名称
     * @param modelVersion 模型版本
     * @param modelType 模型类型
     * @param description 描述
     * @param maxContextLength 最大上下文长度
     * @param supportsStreaming 是否支持流式输出
     * @param inputType 输入类型
     * @param outputFormat 输出格式
     * @param category 模型分类
     * @param isDefault 是否为默认模型
     */
    public ModelInfo(String modelName, String modelVersion, String modelType, String description, 
                   Integer maxContextLength, Boolean supportsStreaming, String inputType, 
                   String outputFormat, String category, Boolean isDefault) {
        this.modelName = modelName;
        this.modelVersion = modelVersion;
        this.modelType = modelType;
        this.description = description;
        this.maxContextLength = maxContextLength;
        this.supportsStreaming = supportsStreaming;
        this.inputType = inputType;
        this.outputFormat = outputFormat;
        this.category = category;
        this.isDefault = isDefault;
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
     * 获取模型版本
     * @return 模型版本
     */
    public String getModelVersion() {
        return modelVersion;
    }

    /**
     * 设置模型版本
     * @param modelVersion 模型版本
     */
    public void setModelVersion(String modelVersion) {
        this.modelVersion = modelVersion;
    }

    /**
     * 获取模型类型
     * @return 模型类型
     */
    public String getModelType() {
        return modelType;
    }

    /**
     * 设置模型类型
     * @param modelType 模型类型
     */
    public void setModelType(String modelType) {
        this.modelType = modelType;
    }

    /**
     * 获取描述
     * @return 描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置描述
     * @param description 描述
     */
    public void setDescription(String description) {
        this.description = description;
    }

    /**
     * 获取能力
     * @return 能力
     */
    public Map<String, Object> getCapabilities() {
        return capabilities;
    }

    /**
     * 设置能力
     * @param capabilities 能力
     */
    public void setCapabilities(Map<String, Object> capabilities) {
        this.capabilities = capabilities;
    }

    /**
     * 获取参数
     * @return 参数
     */
    public Map<String, Object> getParameters() {
        return parameters;
    }

    /**
     * 设置参数
     * @param parameters 参数
     */
    public void setParameters(Map<String, Object> parameters) {
        this.parameters = parameters;
    }
    
    /**
     * 获取最大上下文长度
     * @return 最大上下文长度
     */
    public Integer getMaxContextLength() {
        return maxContextLength;
    }
    
    /**
     * 设置最大上下文长度
     * @param maxContextLength 最大上下文长度
     */
    public void setMaxContextLength(Integer maxContextLength) {
        this.maxContextLength = maxContextLength;
    }
    
    /**
     * 获取最大输入长度
     * @return 最大输入长度
     */
    public Integer getMaxInputLength() {
        return maxInputLength;
    }
    
    /**
     * 设置最大输入长度
     * @param maxInputLength 最大输入长度
     */
    public void setMaxInputLength(Integer maxInputLength) {
        this.maxInputLength = maxInputLength;
    }
    
    /**
     * 获取最大输出长度
     * @return 最大输出长度
     */
    public Integer getMaxOutputLength() {
        return maxOutputLength;
    }
    
    /**
     * 设置最大输出长度
     * @param maxOutputLength 最大输出长度
     */
    public void setMaxOutputLength(Integer maxOutputLength) {
        this.maxOutputLength = maxOutputLength;
    }
    
    /**
     * 获取是否支持流式输出
     * @return 是否支持流式输出
     */
    public Boolean getSupportsStreaming() {
        return supportsStreaming;
    }
    
    /**
     * 设置是否支持流式输出
     * @param supportsStreaming 是否支持流式输出
     */
    public void setSupportsStreaming(Boolean supportsStreaming) {
        this.supportsStreaming = supportsStreaming;
    }
    
    /**
     * 获取输入类型
     * @return 输入类型
     */
    public String getInputType() {
        return inputType;
    }
    
    /**
     * 设置输入类型
     * @param inputType 输入类型
     */
    public void setInputType(String inputType) {
        this.inputType = inputType;
    }
    
    /**
     * 获取输出格式
     * @return 输出格式
     */
    public String getOutputFormat() {
        return outputFormat;
    }
    
    /**
     * 设置输出格式
     * @param outputFormat 输出格式
     */
    public void setOutputFormat(String outputFormat) {
        this.outputFormat = outputFormat;
    }
    
    /**
     * 获取价格信息
     * @return 价格信息
     */
    public Map<String, Object> getPricing() {
        return pricing;
    }
    
    /**
     * 设置价格信息
     * @param pricing 价格信息
     */
    public void setPricing(Map<String, Object> pricing) {
        this.pricing = pricing;
    }
    
    /**
     * 获取是否为默认模型
     * @return 是否为默认模型
     */
    public Boolean getIsDefault() {
        return isDefault;
    }
    
    /**
     * 设置是否为默认模型
     * @param isDefault 是否为默认模型
     */
    public void setIsDefault(Boolean isDefault) {
        this.isDefault = isDefault;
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
     * 获取供应商特定的配置
     * @return 供应商特定的配置
     */
    public Map<String, Object> getProviderConfig() {
        return providerConfig;
    }
    
    /**
     * 设置供应商特定的配置
     * @param providerConfig 供应商特定的配置
     */
    public void setProviderConfig(Map<String, Object> providerConfig) {
        this.providerConfig = providerConfig;
    }
}
