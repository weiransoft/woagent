package com.weiransoft.woagent.core.provider;

import com.weiransoft.woagent.core.connector.ModelConnector;
import com.weiransoft.woagent.core.connector.ConnectorInput;
import com.weiransoft.woagent.core.connector.ConnectorResponse;
import com.weiransoft.woagent.core.cost.annotation.TrackCost;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 默认模型供应商实现
 * 提供了模型供应商的基本实现，使用对接方式执行模型推理
 */
public abstract class DefaultModelProvider implements ModelProvider {

    protected String providerName;
    protected String providerType;
    protected String defaultConnector;
    protected ModelConnector connector;

    /**
     * 构造函数
     * @param providerName 供应商名称
     * @param providerType 供应商类型
     * @param defaultConnector 默认对接方式
     */
    public DefaultModelProvider(String providerName, String providerType, String defaultConnector) {
        this.providerName = providerName;
        this.providerType = providerType;
        this.defaultConnector = defaultConnector;
    }

    @Override
    public String getProviderName() {
        return providerName;
    }

    @Override
    public String getProviderType() {
        return providerType;
    }

    @Override
    public String getDefaultConnector() {
        return defaultConnector;
    }

    @Override
    public void setConnector(ModelConnector connector) {
        this.connector = connector;
    }

    @Override
    public ModelConnector getConnector() {
        return connector;
    }

    @Override
    public Mono<Boolean> initialize(Map<String, Object> config) {
        // 默认实现：初始化成功
        return Mono.just(true);
    }

    @Override
    @TrackCost(
        modelNameParam = "modelName",
        inputParam = "input",
        checkBudget = true
    )
    public Mono<ModelResponse> infer(String modelName, ModelInput input, Map<String, Object> config) {
        // 使用对接方式执行模型推理
        if (connector == null) {
            return Mono.error(new IllegalStateException("Connector not set for provider: " + providerName));
        }

        // 将 ModelInput 转换为 ConnectorInput
        ConnectorInput connectorInput = new ConnectorInput(input.getPrompt(), input.getParameters());

        // 执行对接方式推理
        return connector.infer(modelName, connectorInput, config)
                .map(this::convertToModelResponse);
    }

    @Override
    public Mono<Map<String, ModelInfo>> getModels() {
        // 默认实现：返回空模型列表
        return Mono.just(Map.of());
    }

    @Override
    public Mono<Boolean> healthCheck() {
        // 使用对接方式执行健康检查
        if (connector == null) {
            return Mono.just(false);
        }
        return connector.healthCheck();
    }

    @Override
    public Mono<Boolean> shutdown() {
        // 默认实现：关闭成功
        return Mono.just(true);
    }

    /**
     * 将 ConnectorResponse 转换为 ModelResponse
     * @param connectorResponse 对接方式响应
     * @return 模型响应
     */
    protected ModelResponse convertToModelResponse(ConnectorResponse connectorResponse) {
        ModelResponse modelResponse = new ModelResponse();
        modelResponse.setOutput(connectorResponse.getContent());
        modelResponse.setMetadata(connectorResponse.getMetadata());
        modelResponse.setSuccess(true);
        return modelResponse;
    }
}
