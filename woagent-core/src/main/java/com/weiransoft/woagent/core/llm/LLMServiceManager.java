package com.weiransoft.woagent.core.llm;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import jakarta.annotation.PostConstruct;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * LLM 服务管理器
 * 管理多个 LLM 服务实例，提供服务发现和切换功能
 * 
 * 配置来源：LLMServiceProperties（@ConfigurationProperties）
 */
@Component
public class LLMServiceManager {

    private static final Logger log = LoggerFactory.getLogger(LLMServiceManager.class);

    /**
     * 已注册的 LLM 服务（使用 Caffeine Cache）
     */
    private final Cache<String, LLMService> services;

    /**
     * LLM 服务配置属性
     */
    private final LLMServiceProperties properties;

    /**
     * API Key 可用性映射 (key索引 -> 是否可用)
     */
    private final Map<String, Boolean> apiKeyAvailability = new ConcurrentHashMap<>();

    /**
     * API Key 当前索引 (用于轮询)
     */
    private final AtomicInteger currentKeyIndex = new AtomicInteger(0);

    /**
     * 默认服务名称（从配置中读取，运行时可变）
     */
    private String defaultServiceName;

    /**
     * 默认模型（从配置中读取，运行时可变）
     */
    private String defaultModel;

    /**
     * 构造方法，注入配置属性
     * 
     * @param properties LLM服务配置属性
     */
    public LLMServiceManager(LLMServiceProperties properties) {
        this.services = Caffeine.newBuilder()
            .maximumSize(100)
            .expireAfterAccess(Duration.ofHours(24))
            .recordStats()
            .build();
        this.properties = properties;
        this.defaultServiceName = properties.getDefaultProvider();
        this.defaultModel = properties.getDefaultModel();
    }

    @PostConstruct
    public void init() {
        log.info("初始化 LLM 服务管理器...");
        log.info("默认服务: {}, 默认模型: {}", defaultServiceName, defaultModel);

        // 初始化 OpenAI
        LLMServiceProperties.ProviderConfig openaiCfg = properties.getOpenai();
        log.info("OpenAI 启用: {}, API Key 长度: {}", openaiCfg.isEnabled(),
                openaiCfg.getApiKey() != null ? openaiCfg.getApiKey().length() : 0);
        if (openaiCfg.isEnabled() && openaiCfg.getApiKey() != null && !openaiCfg.getApiKey().isEmpty()) {
            try {
                String model = openaiCfg.getDefaultModel() != null && !openaiCfg.getDefaultModel().isEmpty()
                        ? openaiCfg.getDefaultModel() : "gpt-4o";
                LLMService openaiService;
                if (openaiCfg.getBaseUrl() != null && !openaiCfg.getBaseUrl().isEmpty()) {
                    openaiService = new OpenAILLMService(openaiCfg.getApiKey(), openaiCfg.getBaseUrl(), model);
                } else {
                    openaiService = new OpenAILLMService(openaiCfg.getApiKey(), model);
                }
                registerService("openai", openaiService);
                log.info("OpenAI 服务已注册, model={}", model);
            } catch (Exception e) {
                log.warn("OpenAI 服务初始化失败: {}", e.getMessage());
            }
        }

        // 初始化 DeepSeek
        LLMServiceProperties.ProviderConfig deepseekCfg = properties.getDeepseek();
        log.info("DeepSeek 启用: {}, API Key 长度: {}", deepseekCfg.isEnabled(),
                deepseekCfg.getApiKey() != null ? deepseekCfg.getApiKey().length() : 0);
        if (deepseekCfg.isEnabled() && deepseekCfg.getApiKey() != null && !deepseekCfg.getApiKey().isEmpty()) {
            try {
                String baseUrl = deepseekCfg.getBaseUrl() != null && !deepseekCfg.getBaseUrl().isEmpty()
                        ? deepseekCfg.getBaseUrl() : "https://api.deepseek.com";
                String model = deepseekCfg.getDefaultModel() != null && !deepseekCfg.getDefaultModel().isEmpty()
                        ? deepseekCfg.getDefaultModel() : "deepseek-v4-flash";
                LLMService deepseekService = new DeepSeekLLMService(deepseekCfg.getApiKey(), baseUrl, model);
                registerService("deepseek", deepseekService);
                log.info("DeepSeek 服务已注册, baseUrl={}, model={}", baseUrl, model);
            } catch (Exception e) {
                log.warn("DeepSeek 服务初始化失败: {}", e.getMessage());
            }
        }

        // 初始化 Ollama
        LLMServiceProperties.ProviderConfig ollamaCfg = properties.getOllama();
        log.info("Ollama 启用: {}", ollamaCfg.isEnabled());
        if (ollamaCfg.isEnabled()) {
            try {
                String baseUrl = ollamaCfg.getBaseUrl() != null && !ollamaCfg.getBaseUrl().isEmpty()
                        ? ollamaCfg.getBaseUrl() : "http://localhost:11434";
                String model = ollamaCfg.getDefaultModel() != null && !ollamaCfg.getDefaultModel().isEmpty()
                        ? ollamaCfg.getDefaultModel() : "llama2";
                LLMService ollamaService = new OllamaLLMService(baseUrl, model);
                registerService("ollama", ollamaService);
                log.info("Ollama 服务已注册, baseUrl={}, model={}", baseUrl, model);
            } catch (Exception e) {
                log.warn("Ollama 服务初始化失败: {}", e.getMessage());
            }
        }

        // 初始化阿里云
        LLMServiceProperties.ProviderConfig aliyunCfg = properties.getAliyun();
        log.info("阿里云启用: {}, API Key 长度: {}", aliyunCfg.isEnabled(),
                aliyunCfg.getApiKey() != null ? aliyunCfg.getApiKey().length() : 0);
        if (aliyunCfg.isEnabled()) {
            try {
                if (aliyunCfg.getApiKey() != null && !aliyunCfg.getApiKey().isEmpty()) {
                    String baseUrl = aliyunCfg.getBaseUrl() != null && !aliyunCfg.getBaseUrl().isEmpty()
                            ? aliyunCfg.getBaseUrl() : "https://dashscope.aliyuncs.com/compatible-mode/v1";
                    String model = aliyunCfg.getDefaultModel() != null && !aliyunCfg.getDefaultModel().isEmpty()
                            ? aliyunCfg.getDefaultModel() : "qwen-turbo";
                    LLMService aliyunService = new AliyunLLMService(aliyunCfg.getApiKey(), baseUrl, model);
                    registerService("aliyun", aliyunService);
                    log.info("阿里云服务已注册, baseUrl={}, model={}", baseUrl, model);
                } else {
                    log.warn("阿里云服务未配置 API 密钥，跳过初始化");
                }
            } catch (Exception e) {
                log.warn("阿里云服务初始化失败: {}", e.getMessage());
            }
        }

        // 初始化智谱AI
        LLMServiceProperties.ProviderConfig zhipuCfg = properties.getZhipu();
        log.info("智谱 AI 启用: {}, API Key 长度: {}", zhipuCfg.isEnabled(),
                zhipuCfg.getApiKey() != null ? zhipuCfg.getApiKey().length() : 0);
        if (zhipuCfg.isEnabled() && zhipuCfg.getApiKey() != null && !zhipuCfg.getApiKey().isEmpty()) {
            try {
                String baseUrl = zhipuCfg.getBaseUrl() != null && !zhipuCfg.getBaseUrl().isEmpty()
                        ? zhipuCfg.getBaseUrl() : "https://open.bigmodel.cn/api/paas/v4/chat/completions";
                String model = zhipuCfg.getDefaultModel() != null && !zhipuCfg.getDefaultModel().isEmpty()
                        ? zhipuCfg.getDefaultModel() : "glm-4";
                LLMService zhipuService = new OpenAILLMService(zhipuCfg.getApiKey(), baseUrl, model);
                registerService("zhipu", zhipuService);
                log.info("智谱 AI 服务已注册, baseUrl={}, model={}", baseUrl, model);
            } catch (Exception e) {
                log.warn("智谱 AI 服务初始化失败: {}", e.getMessage());
            }
        }

        // 初始化 MokaAI
        LLMServiceProperties.MokaProviderConfig mokaCfg = properties.getMoka();
        log.info("MokaAI 启用: {}, API Keys 数量: {}",
                mokaCfg.isEnabled(),
                mokaCfg.getApiKeys() != null && !mokaCfg.getApiKeys().isEmpty()
                        ? mokaCfg.getApiKeys().split(",").length : 0);

        if (mokaCfg.isEnabled() && mokaCfg.getApiKeys() != null && !mokaCfg.getApiKeys().isEmpty()) {
            initMokaServices(mokaCfg);
        } else {
            log.warn("MokaAI 服务未初始化: 启用状态={}, API Keys 为空={}",
                    mokaCfg.isEnabled(), mokaCfg.getApiKeys() == null || mokaCfg.getApiKeys().isEmpty());
        }

        // 初始化 VLLM（本地部署的模型服务）
        LLMServiceProperties.ProviderConfig vllmCfg = properties.getVllm();
        log.info("VLLM 启用: {}", vllmCfg.isEnabled());
        if (vllmCfg.isEnabled()) {
            try {
                String baseUrl = vllmCfg.getBaseUrl() != null && !vllmCfg.getBaseUrl().isEmpty()
                        ? vllmCfg.getBaseUrl() : "http://localhost:8000";
                String model = vllmCfg.getDefaultModel() != null && !vllmCfg.getDefaultModel().isEmpty()
                        ? vllmCfg.getDefaultModel() : "default";
                LLMService vllmService = new VLLMLLMService(baseUrl, model);
                registerService("vllm", vllmService);
                log.info("VLLM 服务已注册, baseUrl={}, model={}", baseUrl, model);
            } catch (Exception e) {
                log.warn("VLLM 服务初始化失败: {}", e.getMessage());
            }
        }

        // 初始化自定义Provider（从customProviders列表）
        List<LLMServiceProperties.ProviderConfig> customProviders = properties.getCustomProviders();
        if (customProviders != null) {
            for (int i = 0; i < customProviders.size(); i++) {
                LLMServiceProperties.ProviderConfig cfg = customProviders.get(i);
                if (cfg.isEnabled() && cfg.getApiKey() != null && !cfg.getApiKey().isEmpty()) {
                    try {
                        String name = "custom-" + i;
                        String model = cfg.getDefaultModel() != null && !cfg.getDefaultModel().isEmpty()
                                ? cfg.getDefaultModel() : "gpt-4o";
                        LLMService service = new OpenAILLMService(cfg.getApiKey(), cfg.getBaseUrl(), model);
                        registerService(name, service);
                        log.info("自定义 Provider 已注册: name={}, baseUrl={}, model={}", name, cfg.getBaseUrl(), model);
                    } catch (Exception e) {
                        log.warn("自定义 Provider 初始化失败 (索引={}): {}", i, e.getMessage());
                    }
                }
            }
        }

        log.info("LLM 服务管理器初始化完成, 已注册服务: {}", services.asMap().keySet());
    }

    /**
     * 初始化 MokaAI 服务
     * 支持多 Key 和多 Model 组合注册
     *
     * @param mokaCfg MokaAI 配置
     */
    private void initMokaServices(LLMServiceProperties.MokaProviderConfig mokaCfg) {
        try {
            String[] apiKeys = mokaCfg.getApiKeys().split(",");
            String modelsStr = mokaCfg.getModels() != null ? mokaCfg.getModels() : "";
            String[] models = !modelsStr.isEmpty() ? modelsStr.split(",") : new String[0];

            for (int i = 0; i < apiKeys.length; i++) {
                String apiKey = apiKeys[i].trim();
                if (apiKey.isEmpty()) {
                    continue;
                }

                String keyId = "moka-" + i;

                if (models.length > 0) {
                    for (int j = 0; j < models.length; j++) {
                        String modelFullName = models[j].trim();
                        if (modelFullName.isEmpty()) {
                            continue;
                        }

                        String modelName = modelFullName;
                        if (modelName.startsWith("moka/")) {
                            modelName = modelName.substring(5);
                        }

                        String serviceName = "moka-" + modelName.replaceAll("[^a-zA-Z0-9]", "-") + "-" + i;
                        try {
                            LLMService mokaService = new MokaAILLMService(apiKey, mokaCfg.getBaseUrl(), modelFullName);
                            registerService(serviceName, mokaService);
                            apiKeyAvailability.put(keyId, true);
                            log.info("MokaAI 服务已注册: {} (key索引={}, model={})", serviceName, i, modelFullName);
                        } catch (Exception e) {
                            apiKeyAvailability.put(keyId, false);
                            log.warn("MokaAI 服务注册失败 (key索引={}, model={}): {}", i, modelFullName, e.getMessage());
                        }
                    }
                } else {
                    String defaultModelName = mokaCfg.getDefaultModel() != null && !mokaCfg.getDefaultModel().isEmpty()
                            ? mokaCfg.getDefaultModel() : "glm-4";
                    String serviceName = "moka-" + i;
                    try {
                        LLMService mokaService = new MokaAILLMService(apiKey, mokaCfg.getBaseUrl(), defaultModelName);
                        registerService(serviceName, mokaService);
                        apiKeyAvailability.put(keyId, true);
                        log.info("MokaAI 服务已注册: {} (key索引={})", serviceName, i);
                    } catch (Exception e) {
                        apiKeyAvailability.put(keyId, false);
                        log.warn("MokaAI 服务注册失败 (key索引={}): {}", i, e.getMessage());
                    }
                }
            }

            log.info("MokaAI 初始化完成, API Keys: {}, 可用: {}, 不可用: {}",
                    apiKeys.length,
                    (int) apiKeyAvailability.values().stream().filter(Boolean::booleanValue).count(),
                    (int) apiKeyAvailability.values().stream().filter(v -> !v).count());

        } catch (Exception e) {
            log.warn("MokaAI 服务初始化失败: {}", e.getMessage());
        }
    }

    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "注册 LLM 服务: #name",
            recordParameters = true,
            recordDuration = true,
            source = "llm-service-manager"
    )
    public void registerService(String name, LLMService service) {
        services.put(name, service);
        log.info("注册 LLM 服务: {} ({})", name, service.getType());
    }

    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "注销 LLM 服务: #name",
            recordParameters = true,
            recordDuration = true,
            source = "llm-service-manager"
    )
    public void unregisterService(String name) {
        LLMService service = services.getIfPresent(name);
        if (service != null) {
            services.invalidate(name);
            service.close();
            log.info("注销 LLM 服务: {}", name);
        }
    }

    public Optional<LLMService> getService(String name) {
        return Optional.ofNullable(services.getIfPresent(name));
    }

    /**
     * 响应式获取服务（异步不阻塞）
     *
     * @param name 服务名称
     * @return 包含服务的 Mono
     */
    public Mono<LLMService> getServiceReactive(String name) {
        return Mono.fromCallable(() -> services.getIfPresent(name))
                .subscribeOn(Schedulers.boundedElastic())
                .map(Optional::ofNullable)
                .flatMap(opt -> opt.map(Mono::just).orElseGet(Mono::empty));
    }

    /**
     * 响应式获取默认服务
     *
     * @return 包含默认服务的 Mono
     */
    public Mono<LLMService> getDefaultServiceReactive() {
        return Mono.fromCallable(this::getDefaultService)
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(opt -> opt.map(Mono::just).orElseGet(Mono::empty));
    }

    /**
     * 响应式获取所有可用服务
     *
     * @return 服务列表的 Flux
     */
    public Flux<LLMService> getAllServicesReactive() {
        return Mono.fromCallable(this::getAllServices)
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable);
    }

    /**
     * 响应式获取服务名列表
     *
     * @return 服务名称的 Flux
     */
    public Flux<String> getServiceNamesReactive() {
        return Mono.fromCallable(this::getServiceNames)
                .subscribeOn(Schedulers.boundedElastic())
                .flatMapMany(Flux::fromIterable);
    }

    /**
     * 响应式健康检查
     * 并发检查所有服务的可用性
     *
     * @return 包含健康状态 Map 的 Mono
     */
    public Mono<Map<String, Boolean>> healthCheckReactive() {
        return getAllServicesReactive()
                .flatMap(service -> 
                    // 直接使用响应式链式调用，避免 .block() 阻塞事件循环
                    service.isAvailable()
                        .timeout(Duration.ofSeconds(3))
                        .onErrorReturn(false)
                        .map(available -> Map.entry(service.getName(), Boolean.TRUE.equals(available)))
                        .onErrorResume(e -> {
                            log.warn("服务 {} 健康检查失败: {}", service.getName(), e.getMessage());
                            return Mono.just(Map.entry(service.getName(), false));
                        })
                )
                .collectMap(Map.Entry::getKey, Map.Entry::getValue);
    }

    /**
     * 响应式获取可用 MokaAI 服务
     *
     * @param model 模型名称
     * @return 包含 MokaAI 服务的 Mono
     */
    public Mono<LLMService> getAvailableMokaServiceReactive(String model) {
        return Mono.fromCallable(() -> getAvailableMokaService(model))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(opt -> opt.map(Mono::just).orElseGet(Mono::empty));
    }

    /**
     * 获取默认 LLM 服务
     * 如果默认服务名称对应的服务不存在，且默认服务是 moka，
     * 则尝试构建正确的 MokaAI 服务名称
     */
    public Optional<LLMService> getDefaultService() {
        Optional<LLMService> service = getService(defaultServiceName);
        if (service.isPresent()) {
            return service;
        }

        if ("moka".equals(defaultServiceName) && properties.getMoka().isEnabled()) {
            String mokaModel = properties.getMoka().getDefaultModel();
            String modelToUse = (defaultModel != null && !defaultModel.isEmpty()) ? defaultModel : mokaModel;
            if (modelToUse != null && !modelToUse.isEmpty()) {
                String modelName = modelToUse;
                if (modelName.startsWith("moka/")) {
                    modelName = modelName.substring(5);
                }
                String serviceName = "moka-" + modelName.replaceAll("[^a-zA-Z0-9]", "-") + "-0";
                service = getService(serviceName);
                if (service.isPresent()) {
                    log.info("使用 MokaAI 默认服务: {}", serviceName);
                    return service;
                }
            }

            for (String key : services.asMap().keySet()) {
                if (key.startsWith("moka-")) {
                    log.info("找到 MokaAI 服务作为默认: {}", key);
                    return getService(key);
                }
            }
        }

        return Optional.empty();
    }

    public void setDefaultService(String name) {
        if (services.getIfPresent(name) != null) {
            this.defaultServiceName = name;
            log.info("设置默认 LLM 服务: {}", name);
        } else {
            throw new IllegalArgumentException("服务不存在: " + name);
        }
    }

    public List<String> getServiceNames() {
        return List.copyOf(services.asMap().keySet());
    }

    public List<LLMService> getAllServices() {
        return List.copyOf(services.asMap().values());
    }

    public boolean hasService(String name) {
        return services.getIfPresent(name) != null;
    }

    public List<LLMService> getAvailableServices() {
        return services.asMap().values().stream().toList();
    }

    public void closeAll() {
        services.asMap().values().forEach(LLMService::close);
        services.invalidateAll();
        log.info("所有 LLM 服务已关闭");
    }

    private boolean checkApiKeyHealth(String apiKey, String baseUrl) {
        try {
            WebClient client = WebClient.builder()
                    .baseUrl(baseUrl)
                    .defaultHeader("Authorization", "Bearer " + apiKey)
                    .defaultHeader("Content-Type", "application/json")
                    .build();

            String response = client.get()
                    .uri("/models")
                    .retrieve()
                    .bodyToMono(String.class)
                    .timeout(Duration.ofSeconds(10))
                    .block();

            if (response != null && response.contains("qwen")) {
                log.debug("API Key 健康检查通过");
                return true;
            }
            return true;
        } catch (Exception e) {
            log.warn("API Key 健康检查失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 获取下一个可用的 API Key 索引（线程安全）
     * 使用 AtomicInteger 的 incrementAndGet 方法确保轮询的原子性
     * 
     * @param apiKeysCount API Key 总数
     * @return 可用的 Key 索引，如果所有 Key 都不可用则返回 -1
     */
    private int getNextAvailableKeyIndex(int apiKeysCount) {
        // 使用原子递增确保线程安全的轮询
        int startIndex = currentKeyIndex.getAndIncrement() % apiKeysCount;
        if (startIndex < 0) {
            startIndex += apiKeysCount; // 处理负数情况
        }

        // 从起始索引开始检查所有 Key
        for (int checked = 0; checked < apiKeysCount; checked++) {
            int index = (startIndex + checked) % apiKeysCount;
            String keyId = "moka-" + index;

            if (apiKeyAvailability.getOrDefault(keyId, true)) {
                return index;
            }
        }

        log.warn("所有 MokaAI API Keys 都不可用");
        return -1;
    }

    public void markApiKeyAvailability(String keyId, boolean available) {
        apiKeyAvailability.put(keyId, available);
        if (!available) {
            log.warn("API Key {} 标记为不可用，尝试切换到其他 Key", keyId);
        }
    }

    public Optional<LLMService> getAvailableMokaService(String model) {
        LLMServiceProperties.MokaProviderConfig mokaCfg = properties.getMoka();
        if (!mokaCfg.isEnabled() || mokaCfg.getApiKeys() == null || mokaCfg.getApiKeys().isEmpty()) {
            return Optional.empty();
        }

        String[] apiKeys = mokaCfg.getApiKeys().split(",");
        String modelsStr = mokaCfg.getModels() != null ? mokaCfg.getModels() : "";
        String[] models = !modelsStr.isEmpty()
                ? modelsStr.split(",")
                : new String[0];

        String targetModel = model;
        if (targetModel == null || targetModel.isEmpty()) {
            targetModel = mokaCfg.getDefaultModel() != null && !mokaCfg.getDefaultModel().isEmpty()
                    ? mokaCfg.getDefaultModel() : "glm-4";
        }

        int apiKeysCount = apiKeys.length;
        int maxAttempts = apiKeysCount * 2;

        for (int attempt = 0; attempt < maxAttempts; attempt++) {
            int keyIndex = getNextAvailableKeyIndex(apiKeysCount);
            if (keyIndex < 0) {
                break;
            }

            String apiKey = apiKeys[keyIndex].trim();
            String modelName = targetModel;
            if (modelName.startsWith("moka/")) {
                modelName = modelName.substring(5);
            }
            String serviceName = "moka-" + modelName.replaceAll("[^a-zA-Z0-9]", "-") + "-" + keyIndex;

            Optional<LLMService> service = getService(serviceName);
            if (service.isPresent()) {
                return service;
            }

            serviceName = "moka-" + keyIndex;
            service = getService(serviceName);
            if (service.isPresent()) {
                return service;
            }

            serviceName = "moka";
            service = getService(serviceName);
            if (service.isPresent()) {
                return service;
            }
        }

        log.warn("没有可用的 MokaAI 服务 for model: {}", model);
        return Optional.empty();
    }
}