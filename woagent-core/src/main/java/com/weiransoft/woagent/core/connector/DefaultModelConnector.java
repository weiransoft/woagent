package com.weiransoft.woagent.core.connector;

import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 默认模型对接方式实现
 * 提供了模型对接方式的基本实现，用于测试和默认场景
 */
public abstract class DefaultModelConnector implements ModelConnector {

    protected String connectorName;
    protected String connectorType;

    /**
     * 构造函数
     * @param connectorName 对接方式名称
     * @param connectorType 对接方式类型
     */
    public DefaultModelConnector(String connectorName, String connectorType) {
        this.connectorName = connectorName;
        this.connectorType = connectorType;
    }

    @Override
    public String getConnectorName() {
        return connectorName;
    }

    @Override
    public String getConnectorType() {
        return connectorType;
    }

    @Override
    public Mono<Boolean> initialize(Map<String, Object> config) {
        // 默认实现：初始化成功
        return Mono.just(true);
    }

    @Override
    public Mono<ConnectorResponse> infer(String modelName, ConnectorInput input, Map<String, Object> config) {
        // 默认实现：返回模拟响应
        ConnectorResponse response = new ConnectorResponse(
                "Hello from " + connectorName + " connector!",
                Map.of("prompt_tokens", 10, "completion_tokens", 20, "total_tokens", 30),
                Map.of("model", modelName, "connector", connectorName)
        );
        return Mono.just(response);
    }

    @Override
    public Mono<Boolean> healthCheck() {
        // 默认实现：健康状态为真
        return Mono.just(true);
    }

    @Override
    public Mono<Boolean> shutdown() {
        // 默认实现：关闭成功
        return Mono.just(true);
    }
}
