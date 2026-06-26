package com.weiransoft.woagent.core.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.connector.ModelConnector;
import com.weiransoft.woagent.core.connector.ModelConnectorManager;
import com.weiransoft.woagent.core.entity.ProviderEntity;
import com.weiransoft.woagent.core.provider.DefaultModelProvider;
import com.weiransoft.woagent.core.provider.ModelInfo;
import com.weiransoft.woagent.core.provider.ModelProvider;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.repository.ProviderJpaRepository;
import com.weiransoft.woagent.core.security.EncryptionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import javax.annotation.PostConstruct;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 供应商服务
 * 从数据库加载供应商配置并动态注册到 ModelProviderManager
 * 
 * 功能：
 * - 从数据库加载所有启用的供应商
 * - 根据供应商类型动态创建对应的 Provider 实例
 * - 自动注册到 ModelProviderManager
 */
@Service
public class ProviderService {

    private static final Logger logger = LoggerFactory.getLogger(ProviderService.class);

    /**
     * JSON 序列化/反序列化工具
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 加密密钥，从环境变量或配置中获取
     * 必须配置，不提供默认值以确保安全性
     */
    @Value("${woagent.security.encryption-key:}")
    private String encryptionKey;

    @Value("${woagent.security.encryption-key.min-length:32}")
    private int minEncryptionKeyLength;

    /**
     * 供应商实体仓库
     */
    private final ProviderJpaRepository providerRepository;

    /**
     * 模型供应商管理器
     */
    private final ModelProviderManager modelProviderManager;

    /**
     * 模型对接方式管理器
     */
    private final ModelConnectorManager modelConnectorManager;

    /**
     * 加密服务
     */
    private final EncryptionService encryptionService;

    /**
     * 构造函数
     * 
     * @param providerRepository 供应商实体仓库
     * @param modelProviderManager 模型供应商管理器
     * @param modelConnectorManager 模型对接方式管理器
     * @param encryptionService 加密服务
     */
    @Autowired
    public ProviderService(ProviderJpaRepository providerRepository,
                          ModelProviderManager modelProviderManager,
                          ModelConnectorManager modelConnectorManager,
                          EncryptionService encryptionService) {
        this.providerRepository = providerRepository;
        this.modelProviderManager = modelProviderManager;
        this.modelConnectorManager = modelConnectorManager;
        this.encryptionService = encryptionService;
    }

    /**
     * 初始化时从数据库加载所有启用的供应商
     */
    @PostConstruct
    public void loadProvidersFromDatabase() {
        // 验证加密密钥配置
        validateEncryptionKey();

        logger.info("[ProviderService] 开始从数据库加载供应商配置...");

        // 查询所有启用的供应商
        List<ProviderEntity> enabledProviders = providerRepository.findByEnabledTrueOrderByPriorityDesc();
        
        logger.info("找到 {} 个启用的供应商", enabledProviders.size());
        
        // 遍历并注册每个供应商
        for (ProviderEntity providerEntity : enabledProviders) {
            logger.debug("正在注册供应商: providerName={}, enabled={}", 
                providerEntity.getProviderName(), providerEntity.getEnabled());
            try {
                registerProviderFromEntity(providerEntity);
            } catch (Exception e) {
                logger.error("注册供应商失败: providerName={}, error={}", 
                    providerEntity.getProviderName(), e.getMessage(), e);
            }
        }
        
        logger.info("供应商加载完成，共注册 {} 个供应商", enabledProviders.size());
    }

    /**
     * 从 ProviderEntity 注册 Provider
     * 
     * @param providerEntity 供应商实体
     */
    private void registerProviderFromEntity(ProviderEntity providerEntity) {
        String providerName = providerEntity.getProviderName();
        String providerType = providerEntity.getProviderType();
        String baseUrl = providerEntity.getBaseUrl();
        String defaultConnector = providerEntity.getDefaultConnector();
        
        logger.info("注册供应商: name={}, type={}, baseUrl={}", 
            providerName, providerType, baseUrl);
        
        // 获取对应的对接方式
        ModelConnector connector = modelConnectorManager.getConnector(defaultConnector).block();
        if (connector == null) {
            logger.error("对接方式不存在: connector={}", defaultConnector);
            return;
        }
        
        // 根据供应商类型创建对应的 Provider
        ModelProvider provider = createProvider(providerType, providerName, baseUrl, connector, providerEntity);
        if (provider == null) {
            logger.error("创建 Provider 失败: type={}", providerType);
            return;
        }
        
        // 设置 Provider 属性
        provider.setConnector(connector);
        
        // 初始化 connector
        // 从 ProviderConfig 中提取 API Key 并解密
        String providerConfig = providerEntity.getProviderConfig();
        logger.debug("ProviderConfig: {}", providerConfig);
        String apiKey = extractApiKey(providerConfig);
        logger.debug("提取的 API Key: {}", apiKey);
        String decryptedApiKey = encryptionService.decrypt(apiKey, encryptionKey);
        logger.debug("解密后的 API Key: {}", decryptedApiKey);
        Boolean initResult = connector.initialize(Map.of("baseUrl", baseUrl, "apiKey", decryptedApiKey)).block();
        logger.debug("Connector 初始化结果：connector={}, success={}", defaultConnector, initResult);
        
        // 注册到管理器
        modelProviderManager.registerProvider(provider).block();
        
        logger.info("供应商注册成功：name={}", providerName);
    }

    /**
     * 根据供应商类型创建对应的 Provider 实例
     * 
     * @param providerType 供应商类型
     * @param providerName 供应商名称
     * @param baseUrl API 基础 URL
     * @param connector 对接方式
     * @param providerEntity 供应商实体（包含加密的配置）
     * @return Provider 实例
     */
    private ModelProvider createProvider(String providerType, String providerName, String baseUrl, ModelConnector connector, ProviderEntity providerEntity) {
        // 根据供应商类型创建对应的 Provider
        // 所有 OpenAI 兼容的 API 都使用相同的实现
        // 通过配置区分不同的供应商
        
        DynamicModelProvider provider = new DynamicModelProvider(providerName, providerType, connector);
        
        // 设置自定义配置
        Map<String, Object> config = new HashMap<>();
        config.put("baseUrl", baseUrl);
        
        // 处理加密的配置
        String providerConfig = providerEntity.getProviderConfig();
        if (providerConfig != null && !providerConfig.isEmpty()) {
            try {
                // 解析 JSON 配置
                // 这里简化处理，实际应该使用 JSON 解析库
                if (providerConfig.contains("apiKey")) {
                    // 从 ProviderConfig 中提取 API Key
                    String encryptedApiKey = extractApiKey(providerConfig);
                    if (encryptedApiKey != null && !encryptedApiKey.isEmpty()) {
                        // 解密 API Key
                        String decryptedApiKey = encryptionService.decrypt(encryptedApiKey, encryptionKey);
                        config.put("apiKey", decryptedApiKey);
                    }
                }
            } catch (Exception e) {
                logger.warn("解析供应商配置失败: {}", e.getMessage());
            }
        }
        
        provider.setCustomConfig(config);
        
        // 初始化 Provider
        provider.initialize(config).block();
        
        return provider;
    }

    /**
     * 验证加密密钥配置
     */
    private void validateEncryptionKey() {
        if (encryptionKey == null || encryptionKey.isEmpty()) {
            throw new IllegalStateException(
                "Encryption key is not configured. Please set 'woagent.security.encryption-key' " +
                "environment variable or property. The key must be at least " + minEncryptionKeyLength +
                " characters long for security."
            );
        }

        if (encryptionKey.length() < minEncryptionKeyLength) {
            throw new IllegalStateException(
                "Encryption key is too short. Current length: " + encryptionKey.length() +
                ", minimum required: " + minEncryptionKeyLength + " characters."
            );
        }

        logger.info("Encryption key validated successfully (length: {})", encryptionKey.length());
    }

    /**
     * 从 ProviderConfig JSON 字符串中提取 API Key
     *
     * @param providerConfig JSON 格式的配置
     * @return API Key
     */
    private String extractApiKey(String providerConfig) {
        try {
            // 使用 Jackson 解析 JSON
            JsonNode rootNode = objectMapper.readTree(providerConfig);
            JsonNode apiKeyNode = rootNode.path("apiKey");

            if (apiKeyNode != null && !apiKeyNode.isMissingNode()) {
                return apiKeyNode.asText("");
            }

            logger.warn("配置中未找到 apiKey 字段");
            return "";

        } catch (Exception e) {
            logger.error("解析 API Key 失败：{}", e.getMessage());
            return "";
        }
    }

    /**
     * 动态模型 Provider 实现
     * 用于处理所有 OpenAI 兼容的 API 供应商
     */
    private static class DynamicModelProvider extends DefaultModelProvider {

        private final String providerName;
        private final String providerType;
        private Map<String, Object> customConfig = new HashMap<>();

        public DynamicModelProvider(String providerName, String providerType, ModelConnector connector) {
            super(providerName, providerType, connector.getConnectorName());
            this.providerName = providerName;
            this.providerType = providerType;
            setConnector(connector);
        }

        @Override
        public Mono<Map<String, ModelInfo>> getModels() {
            // 返回空模型列表，由同步服务定期更新
            return Mono.just(Map.of());
        }

        @Override
        public Mono<Boolean> healthCheck() {
            return super.healthCheck();
        }

        /**
         * 设置自定义配置
         * 
         * @param customConfig 自定义配置
         */
        public void setCustomConfig(Map<String, Object> customConfig) {
            this.customConfig = customConfig;
        }
    }
}
