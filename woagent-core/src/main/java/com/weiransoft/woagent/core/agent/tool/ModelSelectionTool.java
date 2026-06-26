package com.weiransoft.woagent.core.agent.tool;

import com.weiransoft.woagent.core.provider.ModelInfo;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.provider.strategy.DefaultModelSelectionStrategy;
import com.weiransoft.woagent.core.provider.strategy.ModelSelectionStrategy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 模型选择工具
 * 提供给智能体用于选择合适的模型
 */
@Component
public class ModelSelectionTool {

    private static final Logger log = LoggerFactory.getLogger(ModelSelectionTool.class);

    private final ModelProviderManager providerManager;
    private final ModelSelectionStrategy selectionStrategy;

    /**
     * 构造方法
     * @param providerManager 模型供应商管理器
     */
    public ModelSelectionTool(ModelProviderManager providerManager) {
        this.providerManager = providerManager;
        this.selectionStrategy = new DefaultModelSelectionStrategy(providerManager);
    }

    /**
     * 选择最佳模型
     * @param providerName 供应商名称
     * @param requirements 需求参数
     * @return 选中的模型信息
     */
    public Mono<ModelInfo> selectBestModel(String providerName, Map<String, Object> requirements) {
        log.info("智能体选择最佳模型，供应商: {}, 需求: {}", providerName, requirements);
        
        return selectionStrategy.selectModel(providerName, requirements)
                .doOnSuccess(model -> log.info("智能体选中模型: {}, 描述: {}", model.getModelName(), model.getDescription()));
    }

    /**
     * 选择多个候选模型
     * @param providerName 供应商名称
     * @param requirements 需求参数
     * @param limit 返回的候选模型数量限制
     * @return 候选模型列表
     */
    public Mono<List<ModelInfo>> selectCandidateModels(String providerName, Map<String, Object> requirements, int limit) {
        log.info("智能体选择候选模型，供应商: {}, 需求: {}, 限制: {}", providerName, requirements, limit);
        
        return selectionStrategy.selectModels(providerName, requirements, limit)
                .doOnSuccess(models -> log.info("智能体选择候选模型数量: {}", models.size()));
    }

    /**
     * 根据分类选择模型
     * @param providerName 供应商名称
     * @param category 模型分类（chat, completion, embedding, rerank 等）
     * @return 选中的模型信息
     */
    public Mono<ModelInfo> selectModelByCategory(String providerName, String category) {
        log.info("智能体根据分类选择模型，供应商: {}, 分类: {}", providerName, category);
        
        return selectionStrategy.selectModelByCategory(providerName, category)
                .doOnSuccess(model -> log.info("智能体选中模型: {}, 分类: {}", model.getModelName(), model.getCategory()));
    }

    /**
     * 获取默认模型
     * @param providerName 供应商名称
     * @return 默认模型信息
     */
    public Mono<ModelInfo> getDefaultModel(String providerName) {
        log.info("智能体获取默认模型，供应商: {}", providerName);
        
        return selectionStrategy.getDefaultModel(providerName)
                .doOnSuccess(model -> log.info("智能体获取默认模型: {}", model.getModelName()));
    }

    /**
     * 获取所有可用模型
     * @param providerName 供应商名称
     * @return 所有可用模型
     */
    public Mono<Map<String, ModelInfo>> getAllModels(String providerName) {
        log.info("智能体获取所有可用模型，供应商: {}", providerName);
        
        return providerManager.getModels(providerName)
                .doOnSuccess(models -> log.info("智能体获取模型数量: {}", models.size()));
    }

    /**
     * 获取所有供应商的所有模型
     * @return 所有供应商的所有模型（按供应商分组）
     */
    public Mono<Map<String, Map<String, ModelInfo>>> getAllModelsFromAllProviders() {
        log.info("智能体获取所有供应商的所有模型");
        
        return providerManager.getAllModels()
                .doOnSuccess(allModels -> {
                    int totalModels = allModels.values().stream()
                            .mapToInt(Map::size)
                            .sum();
                    log.info("智能体获取总模型数量: {}, 供应商数量: {}", totalModels, allModels.size());
                });
    }
}
