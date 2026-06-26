package com.weiransoft.woagent.core.provider.sync;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.entity.ModelEntity;
import com.weiransoft.woagent.core.entity.ProviderEntity;
import com.weiransoft.woagent.core.jpa.ReactiveJpaOperation;
import com.weiransoft.woagent.core.provider.ModelInfo;
import com.weiransoft.woagent.core.provider.ModelProvider;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.repository.ModelJpaRepository;
import com.weiransoft.woagent.core.repository.ProviderJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 模型同步服务
 * 负责同步模型信息到数据库
 */
@Service
@ReactiveJpaOperation
public class ModelSyncService {

    private static final Logger log = LoggerFactory.getLogger(ModelSyncService.class);

    private final ModelProviderManager providerManager;
    private final ProviderJpaRepository providerRepository;
    private final ModelJpaRepository modelRepository;
    private final ObjectMapper objectMapper;
    
    @Value("${model.ollama.api-url:http://localhost:11434/api/generate}")
    private String ollamaApiUrl;
    
    @Value("${model.vllm.api-url:http://localhost:8000}")
    private String vllmApiUrl;

    /**
     * 构造方法
     * @param providerManager 模型供应商管理器
     * @param providerRepository 供应商 Repository
     * @param modelRepository 模型 Repository
     */
    public ModelSyncService(ModelProviderManager providerManager,
                        ProviderJpaRepository providerRepository,
                        ModelJpaRepository modelRepository) {
        this.providerManager = providerManager;
        this.providerRepository = providerRepository;
        this.modelRepository = modelRepository;
        this.objectMapper = new ObjectMapper();
    }

    /**
     * 同步所有供应商的模型信息
     * @return 同步结果
     */
    @Transactional
    public Mono<SyncResult> syncAllModels() {
        log.info("开始同步所有供应商的模型信息");
        
        return providerManager.getAllProviders()
                .flatMap(providers -> {
                    int totalProviders = providers.size();
                    log.info("发现 {} 个供应商", totalProviders);
                    
                    // 顺序同步所有供应商的模型（避免并发问题）
                    return syncProvidersSequentially(providers.values().iterator(), 
                            new SyncResult(0, 0, 0));
                });
    }

    /**
     * 顺序同步供应商列表
     * @param providers 供应商迭代器
     * @param result 累积的同步结果
     * @return 同步结果
     */
    private Mono<SyncResult> syncProvidersSequentially(
            java.util.Iterator<ModelProvider> providers, 
            SyncResult result) {
        
        if (!providers.hasNext()) {
            log.info("同步完成：成功 {} 个供应商，失败 {} 个供应商，总模型数 {}",
                    result.getSuccessCount(), result.getFailureCount(), result.getTotalModels());
            return Mono.just(result);
        }
        
        ModelProvider provider = providers.next();
        return syncProviderModels(provider.getProviderName())
                .flatMap(syncResult -> {
                    SyncResult newResult = new SyncResult(
                            result.getSuccessCount() + syncResult.getSuccessCount(),
                            result.getFailureCount() + syncResult.getFailureCount(),
                            result.getTotalModels() + syncResult.getTotalModels()
                    );
                    return syncProvidersSequentially(providers, newResult);
                });
    }

    /**
     * 同步指定供应商的模型信息
     * @param providerName 供应商名称
     * @return 同步结果
     */
    @Transactional
    public Mono<SyncResult> syncProviderModels(String providerName) {
        log.info("开始同步供应商 {} 的模型信息", providerName);
        
        return providerManager.getProvider(providerName)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("供应商不存在: " + providerName)))
                .flatMap(provider -> {
                    // 获取供应商信息
                    return Mono.fromCallable(() -> providerRepository.findByProviderName(providerName).orElse(null))
                            .subscribeOn(Schedulers.boundedElastic())
                            .flatMap(providerEntity -> {
                                if (providerEntity == null) {
                                    log.warn("供应商 {} 不存在于数据库中，跳过同步", providerName);
                                    return Mono.just(new SyncResult(0, 1, 0));
                                }
                                
                                // 获取模型列表
                                return provider.getModels()
                                        .flatMap(models -> {
                                            // 保存模型记录
                                            return Mono.fromCallable(() -> {
                                                // 删除旧的模型记录
                                                modelRepository.deleteByProviderName(providerName);
                                                
                                                int successCount = 0;
                                                int failureCount = 0;
                                                
                                                // 保存新的模型记录
                                                for (Map.Entry<String, ModelInfo> entry : models.entrySet()) {
                                                    String modelName = entry.getKey();
                                                    ModelInfo modelInfo = entry.getValue();
                                                    
                                                    try {
                                                        ModelEntity modelEntity = convertToEntity(providerName, modelName, modelInfo);
                                                        modelRepository.save(modelEntity);
                                                        successCount++;
                                                    } catch (Exception e) {
                                                        log.error("保存模型 {} 失败: {}", modelName, e.getMessage(), e);
                                                        failureCount++;
                                                    }
                                                }
                                                
                                                // 更新供应商的模型数量和同步时间
                                                providerEntity.setModelCount(models.size());
                                                providerEntity.setLastSyncTime(LocalDateTime.now());
                                                providerRepository.save(providerEntity);
                                                
                                                log.info("供应商 {} 模型同步完成：成功 {} 个，失败 {} 个",
                                                        providerName, successCount, failureCount);
                                                
                                                return new SyncResult(1, 0, models.size());
                                            }).subscribeOn(Schedulers.boundedElastic());
                                        })
                                        .onErrorResume(e -> {
                                            log.error("同步供应商 {} 模型失败: {}", providerName, e.getMessage(), e);
                                            return Mono.just(new SyncResult(0, 1, 0));
                                        });
                            });
                });
    }

    /**
     * 将 ModelInfo 转换为 ModelEntity
     * @param providerName 供应商名称
     * @param modelName 模型名称
     * @param modelInfo 模型信息
     * @return 模型实体
     */
    private ModelEntity convertToEntity(String providerName, String modelName, ModelInfo modelInfo) {
        ModelEntity entity = new ModelEntity(
                providerName,
                modelName,
                modelInfo.getModelType(),
                modelInfo.getCategory()
        );
        
        entity.setModelVersion(modelInfo.getModelVersion());
        entity.setDescription(modelInfo.getDescription());
        entity.setMaxContextLength(modelInfo.getMaxContextLength());
        entity.setMaxInputLength(modelInfo.getMaxInputLength());
        entity.setMaxOutputLength(modelInfo.getMaxOutputLength());
        entity.setSupportsStreaming(modelInfo.getSupportsStreaming());
        entity.setInputType(modelInfo.getInputType());
        entity.setOutputFormat(modelInfo.getOutputFormat());
        entity.setIsDefault(modelInfo.getIsDefault());
        
        // 设置价格信息
        Map<String, Object> pricing = modelInfo.getPricing();
        if (pricing != null) {
            Object inputPrice = pricing.get("inputPrice");
            Object outputPrice = pricing.get("outputPrice");
            Object currency = pricing.get("currency");
            
            if (inputPrice != null) {
                entity.setInputPrice(new BigDecimal(inputPrice.toString()));
            }
            if (outputPrice != null) {
                entity.setOutputPrice(new BigDecimal(outputPrice.toString()));
            }
            if (currency != null) {
                entity.setCurrency(currency.toString());
            }
        }
        
        // 设置 API URL（不同模型可能使用不同的 URL）
        entity.setApiUrl(buildModelApiUrl(providerName, modelName, modelInfo));
        
        // 序列化复杂字段为 JSON
        try {
            if (modelInfo.getCapabilities() != null) {
                entity.setCapabilities(objectMapper.writeValueAsString(modelInfo.getCapabilities()));
            }
            if (modelInfo.getParameters() != null) {
                entity.setParameters(objectMapper.writeValueAsString(modelInfo.getParameters()));
            }
            
            // 构建模型特定配置
            Map<String, Object> modelConfig = new HashMap<>();
            modelConfig.put("providerConfig", modelInfo.getProviderConfig());
            entity.setModelConfig(objectMapper.writeValueAsString(modelConfig));
            
        } catch (Exception e) {
            log.warn("序列化模型 {} 配置失败: {}", modelName, e.getMessage());
        }
        
        entity.setLastSyncTime(LocalDateTime.now());
        
        return entity;
    }

    /**
     * 构建模型 API URL
     * 不同模型可能使用不同的 URL
     * @param providerName 供应商名称
     * @param modelName 模型名称
     * @param modelInfo 模型信息
     * @return 模型 API URL
     */
    private String buildModelApiUrl(String providerName, String modelName, ModelInfo modelInfo) {
        // 从模型信息中获取 API URL
        if (modelInfo.getProviderConfig() != null) {
            Object apiUrl = modelInfo.getProviderConfig().get("apiUrl");
            if (apiUrl != null) {
                return apiUrl.toString();
            }
        }
        
        // 根据供应商和模型名称构建默认 URL
        switch (providerName) {
            case "aliyun":
                // 阿里云不同模型使用不同的端点
                if (modelName.contains("reranker")) {
                    return "https://dashscope.aliyuncs.com/api/v1/services/rerank/generation";
                } else {
                    return "https://dashscope.aliyuncs.com/compatible-mode/v1/chat/completions";
                }
            case "openai":
                return "https://api.openai.com/v1/chat/completions";
            case "ollama":
                return ollamaApiUrl;
            case "vllm":
                return vllmApiUrl;
            default:
                return null;
        }
    }

    /**
     * 同步结果
     */
    public static class SyncResult {
        private final int successCount;
        private final int failureCount;
        private final int totalModels;

        public SyncResult(int successCount, int failureCount, int totalModels) {
            this.successCount = successCount;
            this.failureCount = failureCount;
            this.totalModels = totalModels;
        }

        public int getSuccessCount() {
            return successCount;
        }

        public int getFailureCount() {
            return failureCount;
        }

        public int getTotalModels() {
            return totalModels;
        }
    }
}
