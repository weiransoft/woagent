package com.weiransoft.woagent.core.provider.strategy;

import com.weiransoft.woagent.core.provider.ModelInfo;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 模型选择策略接口
 * 定义了智能体选择模型的策略
 */
public interface ModelSelectionStrategy {

    /**
     * 根据需求选择最佳模型
     * @param providerName 供应商名称
     * @param requirements 需求参数
     * @return 选中的模型信息
     */
    Mono<ModelInfo> selectModel(String providerName, Map<String, Object> requirements);

    /**
     * 根据需求选择多个候选模型
     * @param providerName 供应商名称
     * @param requirements 需求参数
     * @param limit 返回的候选模型数量限制
     * @return 候选模型列表
     */
    Mono<List<ModelInfo>> selectModels(String providerName, Map<String, Object> requirements, int limit);

    /**
     * 根据模型分类选择模型
     * @param providerName 供应商名称
     * @param category 模型分类（chat, completion, embedding, rerank 等）
     * @return 选中的模型信息
     */
    Mono<ModelInfo> selectModelByCategory(String providerName, String category);

    /**
     * 获取默认模型
     * @param providerName 供应商名称
     * @return 默认模型信息
     */
    Mono<ModelInfo> getDefaultModel(String providerName);
}
