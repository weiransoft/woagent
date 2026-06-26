package com.weiransoft.woagent.core.provider.strategy;

import com.weiransoft.woagent.core.provider.ModelInfo;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 默认模型选择策略实现
 * 根据需求参数智能选择最佳模型
 */
public class DefaultModelSelectionStrategy implements ModelSelectionStrategy {

    private static final Logger log = LoggerFactory.getLogger(DefaultModelSelectionStrategy.class);

    private final ModelProviderManager providerManager;

    /**
     * 构造方法
     * @param providerManager 模型供应商管理器
     */
    public DefaultModelSelectionStrategy(ModelProviderManager providerManager) {
        this.providerManager = providerManager;
    }

    @Override
    public Mono<ModelInfo> selectModel(String providerName, Map<String, Object> requirements) {
        log.info("选择模型，供应商: {}, 需求: {}", providerName, requirements);
        
        return providerManager.getModels(providerName)
                .map(models -> {
                    List<ModelInfo> candidates = new ArrayList<>(models.values());
                    
                    // 根据需求过滤和排序模型
                    candidates = filterAndSortModels(candidates, requirements);
                    
                    if (candidates.isEmpty()) {
                        log.warn("未找到符合需求的模型，供应商: {}, 需求: {}", providerName, requirements);
                        throw new IllegalArgumentException("未找到符合需求的模型");
                    }
                    
                    ModelInfo selected = candidates.get(0);
                    log.info("选中模型: {}, 描述: {}", selected.getModelName(), selected.getDescription());
                    return selected;
                });
    }

    @Override
    public Mono<List<ModelInfo>> selectModels(String providerName, Map<String, Object> requirements, int limit) {
        log.info("选择多个模型，供应商: {}, 需求: {}, 限制: {}", providerName, requirements, limit);
        
        return providerManager.getModels(providerName)
                .map(models -> {
                    List<ModelInfo> candidates = new ArrayList<>(models.values());
                    
                    // 根据需求过滤和排序模型
                    candidates = filterAndSortModels(candidates, requirements);
                    
                    // 限制返回数量
                    int actualLimit = Math.min(limit, candidates.size());
                    return candidates.subList(0, actualLimit);
                });
    }

    @Override
    public Mono<ModelInfo> selectModelByCategory(String providerName, String category) {
        log.info("根据分类选择模型，供应商: {}, 分类: {}", providerName, category);
        
        Map<String, Object> requirements = new HashMap<>();
        requirements.put("category", category);
        
        return selectModel(providerName, requirements);
    }

    @Override
    public Mono<ModelInfo> getDefaultModel(String providerName) {
        log.info("获取默认模型，供应商: {}", providerName);
        
        return providerManager.getModels(providerName)
                .map(models -> {
                    // 查找标记为默认的模型
                    Optional<ModelInfo> defaultModel = models.values().stream()
                            .filter(model -> Boolean.TRUE.equals(model.getIsDefault()))
                            .findFirst();
                    
                    if (defaultModel.isPresent()) {
                        ModelInfo selected = defaultModel.get();
                        log.info("默认模型: {}, 描述: {}", selected.getModelName(), selected.getDescription());
                        return selected;
                    }
                    
                    // 如果没有默认模型，返回第一个模型
                    if (!models.isEmpty()) {
                        ModelInfo firstModel = models.values().iterator().next();
                        log.warn("未找到默认模型，使用第一个模型: {}", firstModel.getModelName());
                        return firstModel;
                    }
                    
                    log.error("供应商没有可用模型，供应商: {}", providerName);
                    throw new IllegalArgumentException("供应商没有可用模型");
                });
    }

    /**
     * 根据需求过滤和排序模型
     * @param models 模型列表
     * @param requirements 需求参数
     * @return 过滤和排序后的模型列表
     */
    private List<ModelInfo> filterAndSortModels(List<ModelInfo> models, Map<String, Object> requirements) {
        List<ModelInfo> filtered = models;
        
        // 按分类过滤
        String category = (String) requirements.get("category");
        if (category != null && !category.isEmpty()) {
            filtered = filtered.stream()
                    .filter(model -> category.equals(model.getCategory()))
                    .collect(Collectors.toList());
        }
        
        // 按输入类型过滤
        String inputType = (String) requirements.get("inputType");
        if (inputType != null && !inputType.isEmpty()) {
            filtered = filtered.stream()
                    .filter(model -> inputType.equals(model.getInputType()))
                    .collect(Collectors.toList());
        }
        
        // 按输出格式过滤
        String outputFormat = (String) requirements.get("outputFormat");
        if (outputFormat != null && !outputFormat.isEmpty()) {
            filtered = filtered.stream()
                    .filter(model -> outputFormat.equals(model.getOutputFormat()))
                    .collect(Collectors.toList());
        }
        
        // 按是否支持流式输出过滤
        Boolean supportsStreaming = (Boolean) requirements.get("supportsStreaming");
        if (supportsStreaming != null) {
            filtered = filtered.stream()
                    .filter(model -> supportsStreaming.equals(model.getSupportsStreaming()))
                    .collect(Collectors.toList());
        }
        
        // 按最大上下文长度过滤
        Integer minContextLength = (Integer) requirements.get("minContextLength");
        if (minContextLength != null) {
            filtered = filtered.stream()
                    .filter(model -> model.getMaxContextLength() != null 
                            && model.getMaxContextLength() >= minContextLength)
                    .collect(Collectors.toList());
        }
        
        // 排序：优先选择默认模型，然后按上下文长度降序
        filtered.sort((a, b) -> {
            // 默认模型优先
            if (Boolean.TRUE.equals(a.getIsDefault()) && !Boolean.TRUE.equals(b.getIsDefault())) {
                return -1;
            }
            if (!Boolean.TRUE.equals(a.getIsDefault()) && Boolean.TRUE.equals(b.getIsDefault())) {
                return 1;
            }
            
            // 按上下文长度降序
            Integer aLength = a.getMaxContextLength() != null ? a.getMaxContextLength() : 0;
            Integer bLength = b.getMaxContextLength() != null ? b.getMaxContextLength() : 0;
            return bLength.compareTo(aLength);
        });
        
        return filtered;
    }
}
