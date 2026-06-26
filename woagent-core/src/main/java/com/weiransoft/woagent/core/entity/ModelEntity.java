package com.weiransoft.woagent.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 模型实体
 * 存储模型的详细信息和配置
 * 
 * 用于：
 * - 模型管理
 * - 模型选择
 * - 动态调整
 */
@Entity
@Table(name = "models", indexes = {
    @Index(name = "idx_model_provider", columnList = "provider_name"),
    @Index(name = "idx_model_name", columnList = "model_name"),
    @Index(name = "idx_model_type", columnList = "model_type"),
    @Index(name = "idx_model_category", columnList = "category"),
    @Index(name = "idx_model_enabled", columnList = "enabled"),
    @Index(name = "idx_model_default", columnList = "is_default"),
    @Index(name = "idx_model_updated_at", columnList = "updated_at")
})
public class ModelEntity {

    /**
     * 记录 ID（主键）
     */
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", length = 36, nullable = false)
    private String id;

    /**
     * 供应商名称
     */
    @Column(name = "provider_name", length = 50, nullable = false)
    private String providerName;

    /**
     * 模型名称
     */
    @Column(name = "model_name", length = 100, nullable = false)
    private String modelName;

    /**
     * 模型版本
     */
    @Column(name = "model_version", length = 50)
    private String modelVersion;

    /**
     * 模型类型
     */
    @Column(name = "model_type", length = 50, nullable = false)
    private String modelType;

    /**
     * 模型分类（chat, completion, embedding, rerank 等）
     */
    @Column(name = "category", length = 50, nullable = false)
    private String category;

    /**
     * 模型描述
     */
    @Column(name = "description", length = 500)
    private String description;

    /**
     * 最大上下文长度（token 数）
     */
    @Column(name = "max_context_length")
    private Integer maxContextLength;

    /**
     * 最大输入长度（token 数）
     */
    @Column(name = "max_input_length")
    private Integer maxInputLength;

    /**
     * 最大输出长度（token 数）
     */
    @Column(name = "max_output_length")
    private Integer maxOutputLength;

    /**
     * 是否支持流式输出
     */
    @Column(name = "supports_streaming", nullable = false)
    private Boolean supportsStreaming = false;

    /**
     * 支持的输入类型（text, image, audio, video 等）
     */
    @Column(name = "input_type", length = 50)
    private String inputType;

    /**
     * 支持的输出格式（json, text, structured 等）
     */
    @Column(name = "output_format", length = 50)
    private String outputFormat;

    /**
     * 输入价格（每 1K tokens）
     */
    @Column(name = "input_price", precision = 10)
    private BigDecimal inputPrice;

    /**
     * 输出价格（每 1K tokens）
     */
    @Column(name = "output_price", precision = 10)
    private BigDecimal outputPrice;

    /**
     * 货币单位
     */
    @Column(name = "currency", length = 10)
    private String currency;

    /**
     * 是否为默认模型
     */
    @Column(name = "is_default", nullable = false)
    private Boolean isDefault = false;

    /**
     * 是否启用
     */
    @Column(name = "enabled", nullable = false)
    private Boolean enabled = true;

    /**
     * 模型 API URL（不同模型可能使用不同的 URL）
     */
    @Column(name = "api_url", length = 500)
    private String apiUrl;

    /**
     * 模型特定配置（JSON 格式）
     */
    @Column(name = "model_config", columnDefinition = "TEXT")
    private String modelConfig;

    /**
     * 能力（JSON 格式）
     */
    @Column(name = "capabilities", columnDefinition = "TEXT")
    private String capabilities;

    /**
     * 参数（JSON 格式）
     */
    @Column(name = "parameters", columnDefinition = "TEXT")
    private String parameters;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    /**
     * 最后同步时间
     */
    @Column(name = "last_sync_time")
    private LocalDateTime lastSyncTime;

    /**
     * 构造方法
     */
    public ModelEntity() {
    }

    /**
     * 构造方法
     * @param providerName 供应商名称
     * @param modelName 模型名称
     * @param modelType 模型类型
     * @param category 模型分类
     */
    public ModelEntity(String providerName, String modelName, String modelType, String category) {
        this.providerName = providerName;
        this.modelName = modelName;
        this.modelType = modelType;
        this.category = category;
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 更新时间
     */
    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    /**
     * 获取记录 ID
     * @return 记录 ID
     */
    public String getId() {
        return id;
    }

    /**
     * 设置记录 ID
     * @param id 记录 ID
     */
    public void setId(String id) {
        this.id = id;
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
     * 获取模型描述
     * @return 模型描述
     */
    public String getDescription() {
        return description;
    }

    /**
     * 设置模型描述
     * @param description 模型描述
     */
    public void setDescription(String description) {
        this.description = description;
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
     * 获取输入价格
     * @return 输入价格
     */
    public BigDecimal getInputPrice() {
        return inputPrice;
    }

    /**
     * 设置输入价格
     * @param inputPrice 输入价格
     */
    public void setInputPrice(BigDecimal inputPrice) {
        this.inputPrice = inputPrice;
    }

    /**
     * 获取输出价格
     * @return 输出价格
     */
    public BigDecimal getOutputPrice() {
        return outputPrice;
    }

    /**
     * 设置输出价格
     * @param outputPrice 输出价格
     */
    public void setOutputPrice(BigDecimal outputPrice) {
        this.outputPrice = outputPrice;
    }

    /**
     * 获取货币单位
     * @return 货币单位
     */
    public String getCurrency() {
        return currency;
    }

    /**
     * 设置货币单位
     * @param currency 货币单位
     */
    public void setCurrency(String currency) {
        this.currency = currency;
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
     * 获取是否启用
     * @return 是否启用
     */
    public Boolean getEnabled() {
        return enabled;
    }

    /**
     * 设置是否启用
     * @param enabled 是否启用
     */
    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    /**
     * 获取模型 API URL
     * @return 模型 API URL
     */
    public String getApiUrl() {
        return apiUrl;
    }

    /**
     * 设置模型 API URL
     * @param apiUrl 模型 API URL
     */
    public void setApiUrl(String apiUrl) {
        this.apiUrl = apiUrl;
    }

    /**
     * 获取模型特定配置
     * @return 模型特定配置
     */
    public String getModelConfig() {
        return modelConfig;
    }

    /**
     * 设置模型特定配置
     * @param modelConfig 模型特定配置
     */
    public void setModelConfig(String modelConfig) {
        this.modelConfig = modelConfig;
    }

    /**
     * 获取能力
     * @return 能力
     */
    public String getCapabilities() {
        return capabilities;
    }

    /**
     * 设置能力
     * @param capabilities 能力
     */
    public void setCapabilities(String capabilities) {
        this.capabilities = capabilities;
    }

    /**
     * 获取参数
     * @return 参数
     */
    public String getParameters() {
        return parameters;
    }

    /**
     * 设置参数
     * @param parameters 参数
     */
    public void setParameters(String parameters) {
        this.parameters = parameters;
    }

    /**
     * 获取创建时间
     * @return 创建时间
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * 设置创建时间
     * @param createdAt 创建时间
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    /**
     * 获取更新时间
     * @return 更新时间
     */
    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    /**
     * 设置更新时间
     * @param updatedAt 更新时间
     */
    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    /**
     * 获取最后同步时间
     * @return 最后同步时间
     */
    public LocalDateTime getLastSyncTime() {
        return lastSyncTime;
    }

    /**
     * 设置最后同步时间
     * @param lastSyncTime 最后同步时间
     */
    public void setLastSyncTime(LocalDateTime lastSyncTime) {
        this.lastSyncTime = lastSyncTime;
    }
}
