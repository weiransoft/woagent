package com.weiransoft.woagent.core.provider;

import com.weiransoft.woagent.core.connector.ModelConnector;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * 模型供应商接口
 * 定义了模型供应商的基本方法，如 Kimi、MiniMax、OpenAI 等
 */
public interface ModelProvider {

    /**
     * 获取供应商名称
     * @return 供应商名称
     */
    String getProviderName();

    /**
     * 获取供应商类型
     * @return 供应商类型
     */
    String getProviderType();

    /**
     * 获取默认对接方式
     * @return 默认对接方式名称
     */
    String getDefaultConnector();

    /**
     * 设置对接方式
     * @param connector 模型对接方式
     */
    void setConnector(ModelConnector connector);

    /**
     * 获取对接方式
     * @return 模型对接方式
     */
    ModelConnector getConnector();

    /**
     * 初始化供应商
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
    Mono<ModelResponse> infer(String modelName, ModelInput input, Map<String, Object> config);

    /**
     * 获取模型列表
     * @return 模型列表
     */
    Mono<Map<String, ModelInfo>> getModels();

    /**
     * 检查供应商健康状态
     * @return 健康状态
     */
    Mono<Boolean> healthCheck();

    /**
     * 关闭供应商
     * @return 是否成功
     */
    Mono<Boolean> shutdown();
}
