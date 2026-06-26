package com.weiransoft.woagent.core.provider;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模型提供商管理器
 */
@Component
public class ModelProviderManager {

    private final Map<String, ModelProvider> providers = new ConcurrentHashMap<>();

    /**
     * 注册模型提供商
     * @param provider 模型提供商
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Registering model provider",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true,
            providerParam = "provider"
    )
    public Mono<Boolean> registerProvider(ModelProvider provider) {
        providers.put(provider.getProviderName(), provider);
        return Mono.just(true);
    }

    /**
     * 注销模型提供商
     * @param providerName 提供商名称
     * @return 是否成功
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Unregistering model provider",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true,
            providerParam = "providerName"
    )
    public Mono<Boolean> unregisterProvider(String providerName) {
        providers.remove(providerName);
        return Mono.just(true);
    }

    /**
     * 获取模型提供商
     * @param providerName 提供商名称
     * @return 模型提供商
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Getting model provider",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true,
            providerParam = "providerName"
    )
    public Mono<ModelProvider> getProvider(String providerName) {
        return Mono.justOrEmpty(providers.get(providerName));
    }

    /**
     * 获取所有模型提供商
     * @return 模型提供商映射
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Getting all model providers",
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<Map<String, ModelProvider>> getAllProviders() {
        return Mono.just(providers);
    }

    /**
     * 检查模型提供商是否存在
     * @param providerName 提供商名称
     * @return 是否存在
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Checking if model provider exists",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true,
            providerParam = "providerName"
    )
    public Mono<Boolean> exists(String providerName) {
        return Mono.just(providers.containsKey(providerName));
    }

    /**
     * 获取指定供应商的模型列表
     * @param providerName 提供商名称
     * @return 模型列表
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Getting models from provider",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true,
            providerParam = "providerName"
    )
    public Mono<Map<String, ModelInfo>> getModels(String providerName) {
        return getProvider(providerName)
                .switchIfEmpty(Mono.error(new IllegalArgumentException("供应商不存在: " + providerName)))
                .flatMap(ModelProvider::getModels);
    }

    /**
     * 获取所有供应商的所有模型
     * @return 所有模型列表（按供应商分组）
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "Getting all models from all providers",
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<Map<String, Map<String, ModelInfo>>> getAllModels() {
        return Mono.fromCallable(() -> {
            Map<String, Map<String, ModelInfo>> allModels = new ConcurrentHashMap<>();
            for (Map.Entry<String, ModelProvider> entry : providers.entrySet()) {
                String providerName = entry.getKey();
                ModelProvider provider = entry.getValue();
                Map<String, ModelInfo> models = provider.getModels().block();
                if (models != null) {
                    allModels.put(providerName, models);
                }
            }
            return allModels;
        });
    }
}
