package com.weiransoft.woagent.core.agent.tool;

import com.weiransoft.woagent.core.provider.ModelInfo;
import com.weiransoft.woagent.core.provider.ModelProvider;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.cost.service.CostTracker;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 供应商选择工具
 * 提供给智能体用于选择合适的供应商，基于 cost、性能、可用性等因素
 */
@Component
public class ProviderSelectionTool {

    private static final Logger log = LoggerFactory.getLogger(ProviderSelectionTool.class);

    private final ModelProviderManager providerManager;
    private final CostTracker costTracker;

    /**
     * 构造方法
     * @param providerManager 模型供应商管理器
     * @param costTracker 成本跟踪器
     */
    public ProviderSelectionTool(ModelProviderManager providerManager, CostTracker costTracker) {
        this.providerManager = providerManager;
        this.costTracker = costTracker;
    }

    /**
     * 选择最佳供应商
     * @param requirements 需求参数
     * @return 选中的供应商名称
     */
    public Mono<String> selectBestProvider(Map<String, Object> requirements) {
        log.info("智能体选择最佳供应商，需求: {}", requirements);
        
        return getAllProvidersWithMetrics()
                .map(providers -> {
                    // 根据需求过滤和排序供应商
                    List<ProviderMetric> candidates = filterAndSortProviders(providers, requirements);
                    
                    if (candidates.isEmpty()) {
                        log.warn("未找到符合需求的供应商，需求: {}", requirements);
                        throw new IllegalArgumentException("未找到符合需求的供应商");
                    }
                    
                    ProviderMetric selected = candidates.get(0);
                    log.info("智能体选中供应商: {}, 得分: {}", selected.providerName, selected.score);
                    return selected.providerName;
                });
    }

    /**
     * 选择多个候选供应商
     * @param requirements 需求参数
     * @param limit 返回的候选供应商数量限制
     * @return 候选供应商名称列表
     */
    public Mono<List<String>> selectCandidateProviders(Map<String, Object> requirements, int limit) {
        log.info("智能体选择候选供应商，需求: {}, 限制: {}", requirements, limit);
        
        return getAllProvidersWithMetrics()
                .map(providers -> {
                    // 根据需求过滤和排序供应商
                    List<ProviderMetric> candidates = filterAndSortProviders(providers, requirements);
                    
                    // 限制返回数量
                    int actualLimit = Math.min(limit, candidates.size());
                    return candidates.subList(0, actualLimit).stream()
                            .map(metric -> metric.providerName)
                            .collect(Collectors.toList());
                });
    }

    /**
     * 根据模型分类选择供应商
     * @param category 模型分类（chat, completion, embedding, rerank 等）
     * @return 选中的供应商名称
     */
    public Mono<String> selectProviderByCategory(String category) {
        log.info("智能体根据分类选择供应商，分类: {}", category);
        
        Map<String, Object> requirements = new HashMap<>();
        requirements.put("category", category);
        
        return selectBestProvider(requirements);
    }

    /**
     * 获取默认供应商
     * @return 默认供应商名称
     */
    public Mono<String> getDefaultProvider() {
        log.info("智能体获取默认供应商");
        
        return getAllProvidersWithMetrics()
                .map(providers -> {
                    // 选择得分最高的供应商作为默认供应商
                    Optional<ProviderMetric> defaultProvider = providers.stream()
                            .max(Comparator.comparingDouble(p -> p.score));
                    
                    if (defaultProvider.isPresent()) {
                        String selected = defaultProvider.get().providerName;
                        log.info("智能体获取默认供应商: {}", selected);
                        return selected;
                    }
                    
                    log.error("没有可用的供应商");
                    throw new IllegalArgumentException("没有可用的供应商");
                });
    }

    /**
     * 获取所有可用供应商
     * @return 所有可用供应商名称列表
     */
    public Mono<List<String>> getAllProviders() {
        log.info("智能体获取所有可用供应商");
        
        return providerManager.getAllProviders()
                .map(providers -> {
                    List<String> providerNames = new ArrayList<>(providers.keySet());
                    log.info("智能体获取供应商数量: {}", providerNames.size());
                    return providerNames;
                });
    }

    /**
     * 获取所有供应商及其指标
     * @return 供应商指标列表
     */
    private Mono<List<ProviderMetric>> getAllProvidersWithMetrics() {
        return providerManager.getAllProviders()
                .flatMap(providers -> {
                    List<Mono<ProviderMetric>> metrics = new ArrayList<>();
                    
                    for (Map.Entry<String, ModelProvider> entry : providers.entrySet()) {
                        String providerName = entry.getKey();
                        ModelProvider provider = entry.getValue();
                        
                        Mono<ProviderMetric> metric = calculateProviderMetric(providerName, provider);
                        metrics.add(metric);
                    }
                    
                    return Mono.zip(metrics, objects -> {
                        List<ProviderMetric> result = new ArrayList<>();
                        for (Object obj : objects) {
                            result.add((ProviderMetric) obj);
                        }
                        return result;
                    });
                });
    }

    /**
     * 计算供应商指标
     * @param providerName 供应商名称
     * @param provider 供应商
     * @return 供应商指标
     */
    private Mono<ProviderMetric> calculateProviderMetric(String providerName, ModelProvider provider) {
        return Mono.zip(
                // 健康检查
                provider.healthCheck().defaultIfEmpty(false),
                
                // 获取模型列表
                provider.getModels().defaultIfEmpty(Map.of())
        ).map(tuple -> {
            Boolean healthy = tuple.getT1();
            Map<String, ModelInfo> models = tuple.getT2();
            
            // 基于真实定价的成本计算
            Double cost = calculateRealCost(providerName, models);
            
            // 计算得分：健康状态 + 模型数量 - 成本
            double score = 0.0;
            if (healthy) {
                score += 50.0; // 健康供应商加分
            }
            score += models.size() * 10.0; // 模型数量加分
            score -= cost * 10.0; // 成本扣分
            
            return new ProviderMetric(
                    providerName,
                    healthy,
                    models.size(),
                    cost,
                    score
            );
        });
    }

    /**
     * 根据需求过滤和排序供应商
     * @param providers 供应商指标列表
     * @param requirements 需求参数
     * @return 过滤和排序后的供应商列表
     */
    private List<ProviderMetric> filterAndSortProviders(List<ProviderMetric> providers, Map<String, Object> requirements) {
        List<ProviderMetric> filtered = providers;
        
        // 按健康状态过滤
        Boolean requireHealthy = (Boolean) requirements.get("requireHealthy");
        if (requireHealthy != null && requireHealthy) {
            filtered = filtered.stream()
                    .filter(metric -> metric.healthy)
                    .collect(Collectors.toList());
        }
        
        // 按模型分类过滤
        String category = (String) requirements.get("category");
        if (category != null && !category.isEmpty()) {
            // 这里需要获取每个供应商的模型列表进行过滤
            // 简化处理，暂时不过滤
        }
        
        // 按最大成本过滤
        Double maxCost = (Double) requirements.get("maxCost");
        if (maxCost != null) {
            filtered = filtered.stream()
                    .filter(metric -> metric.cost <= maxCost)
                    .collect(Collectors.toList());
        }
        
        // 按得分降序排序
        filtered.sort((a, b) -> Double.compare(b.score, a.score));
        
        return filtered;
    }

    /**
     * 基于真实定价计算成本
     * @param providerName 供应商名称
     * @param models 模型信息列表
     * @return 计算的成本
     */
    private Double calculateRealCost(String providerName, Map<String, ModelInfo> models) {
        if (models == null || models.isEmpty()) {
            return 0.0;
        }

        // 计算平均成本
        double totalCost = 0.0;
        int modelCount = 0;

        for (ModelInfo model : models.values()) {
            // 使用模型的输入和输出成本进行计算
            double inputCost = 0.0;
            double outputCost = 0.0;
            
            // 从pricing映射中获取价格信息
            if (model.getPricing() != null) {
                Object inputCostObj = model.getPricing().get("input");
                Object outputCostObj = model.getPricing().get("output");
                
                if (inputCostObj != null) {
                    try {
                        inputCost = Double.parseDouble(inputCostObj.toString());
                    } catch (NumberFormatException e) {
                        log.warn("Invalid input cost format: {}", inputCostObj);
                    }
                }
                
                if (outputCostObj != null) {
                    try {
                        outputCost = Double.parseDouble(outputCostObj.toString());
                    } catch (NumberFormatException e) {
                        log.warn("Invalid output cost format: {}", outputCostObj);
                    }
                }
            }
            
            double averageCost = (inputCost + outputCost) / 2.0;
            totalCost += averageCost;
            modelCount++;
        }

        // 返回平均成本
        return modelCount > 0 ? totalCost / modelCount : 0.0;
    }

    /**
     * 供应商指标
     */
    private static class ProviderMetric {
        String providerName;
        Boolean healthy;
        Integer modelCount;
        Double cost;
        Double score;

        ProviderMetric(String providerName, Boolean healthy, Integer modelCount, Double cost, Double score) {
            this.providerName = providerName;
            this.healthy = healthy;
            this.modelCount = modelCount;
            this.cost = cost;
            this.score = score;
        }
    }
}
