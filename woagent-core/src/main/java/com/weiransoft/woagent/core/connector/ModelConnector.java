package com.weiransoft.woagent.core.connector;

import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 模型对接方式接口
 * 定义了与模型供应商交互的技术实现方式，如 openai、ollama、vllm 等
 */
public interface ModelConnector {

    /**
     * 获取对接方式名称
     * @return 对接方式名称
     */
    String getConnectorName();

    /**
     * 获取对接方式类型
     * @return 对接方式类型
     */
    String getConnectorType();

    /**
     * 初始化对接方式
     * @param config 配置
     * @return 是否成功
     */
    Mono<Boolean> initialize(Map<String, Object> config);

    /**
     * 执行模型推理
     * @param modelName 模型名称
     * @param input 输入
     * @param config 配置
     * @return 推理结果
     */
    Mono<ConnectorResponse> infer(String modelName, ConnectorInput input, Map<String, Object> config);

    /**
     * 检查对接方式健康状态
     * @return 健康状态
     */
    Mono<Boolean> healthCheck();

    /**
     * 关闭对接方式
     * @return 是否成功
     */
    Mono<Boolean> shutdown();
}
