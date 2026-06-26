package com.weiransoft.woagent.core.reranker;

import com.weiransoft.woagent.core.provider.ModelProvider;
import com.weiransoft.woagent.core.provider.ModelProviderManager;
import com.weiransoft.woagent.core.provider.ModelInput;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Qwen3 重排序服务实现
 * 支持本地部署的 Qwen3-Reranker 模型和远程 API 调用
 * 
 * 支持的部署方式：
 * 1. vLLM 部署（推荐）- 提供 OpenAI 兼容 API
 * 2. Ollama 部署
 * 3. HuggingFace Inference Endpoints
 * 4. 阿里云百炼平台
 * 
 * 模型尺寸：
 * - Qwen3-Reranker-0.6B：轻量级，适合低资源环境
 * - Qwen3-Reranker-4B：平衡版，适合一般生产环境
 * - Qwen3-Reranker-8B：高性能版，适合高精度需求
 */
@Component
public class Qwen3RerankerService implements RerankerService {

    private static final Logger log = LoggerFactory.getLogger(Qwen3RerankerService.class);

    /**
     * 默认模型名称
     */
    private static final String DEFAULT_MODEL = "Qwen3-Reranker-8B";

    /**
     * 服务配置
     */
    private String modelName;
    private boolean available = false;
    private int maxRetries = 3;
    private long timeoutMs = 30000;

    /**
     * 模型供应商管理器
     */
    private ModelProviderManager modelProviderManager;

    /**
     * 响应缓存
     */
    private ConcurrentHashMap<String, List<RerankResult>> cache;

    /**
     * 构造函数，通过构造器注入依赖
     * @param modelProviderManager 模型供应商管理器
     */
    public Qwen3RerankerService(ModelProviderManager modelProviderManager) {
        this.modelProviderManager = modelProviderManager;
        this.cache = new ConcurrentHashMap<>();
        log.info("Qwen3 重排序服务初始化");
    }

    /**
     * 带配置的构造函数
     * @param config 配置参数
     */
    public Qwen3RerankerService withConfig(Map<String, Object> config) {
        this.modelProviderManager = null;
        this.cache = new ConcurrentHashMap<>();
        initialize(config);
        return this;
    }

    @Override
    public boolean initialize(Map<String, Object> config) {
        log.info("初始化 Qwen3 重排序服务，配置: {}", config);

        try {
            // 读取配置
            this.modelName = (String) config.getOrDefault("modelName", DEFAULT_MODEL);
            this.maxRetries = (Integer) config.getOrDefault("maxRetries", 3);
            this.timeoutMs = ((Number) config.getOrDefault("timeoutMs", 30000L)).longValue();

            // 检查服务可用性
            this.available = healthCheck();

            log.info("Qwen3 重排序服务初始化完成，可用: {}, 模型: {}", 
                    available, modelName);
            return available;

        } catch (Exception e) {
            log.error("初始化 Qwen3 重排序服务失败: {}", e.getMessage(), e);
            return false;
        }
    }

    @Override
    public List<RerankResult> rerank(String query, List<String> documents) {
        return rerank(query, documents, new RerankOptions());
    }

    @Override
    public List<RerankResult> rerank(String query, List<String> documents, RerankOptions options) {
        if (documents == null || documents.isEmpty()) {
            log.warn("待排序文档列表为空");
            return Collections.emptyList();
        }

        if (query == null || query.isEmpty()) {
            log.warn("查询为空，返回原始顺序");
            return createDefaultResults(documents);
        }

        // 如果服务不可用，返回默认排序（基于文档长度）
        if (!available) {
            log.warn("Qwen3 重排序服务不可用，使用默认排序");
            return createDefaultResults(documents);
        }

        // 构建缓存键
        String cacheKey = generateCacheKey(query, documents);
        List<RerankResult> cachedResult = cache.get(cacheKey);
        if (cachedResult != null) {
            log.debug("使用缓存的重排序结果");
            return cachedResult;
        }

        try {
            // 使用 LLM Provider 调用重排序模型
            List<RerankResult> results = callRerankWithProvider(query, documents, options);

            // 缓存结果
            if (results.size() <= 100) { // 只缓存小型结果集
                cache.put(cacheKey, results);
            }

            return results;

        } catch (Exception e) {
            log.error("重排序失败: {}", e.getMessage(), e);
            return createDefaultResults(documents);
        }
    }

    /**
     * 使用 LLM Provider 调用重排序模型
     */
    private List<RerankResult> callRerankWithProvider(String query, List<String> documents, RerankOptions options) {
        try {
            // 获取所有可用的模型供应商
            Map<String, ModelProvider> allProviders = modelProviderManager.getAllProviders().block();
            if (allProviders == null || allProviders.isEmpty()) {
                throw new IllegalStateException("没有可用的模型供应商");
            }

            // 选择第一个可用的供应商
            ModelProvider provider = allProviders.values().iterator().next();
            log.debug("使用模型供应商: {}", provider.getProviderName());

            // 构建重排序请求
            Map<String, Object> request = new HashMap<>();
            request.put("model", modelName);
            request.put("query", query);
            request.put("documents", documents);
            request.put("top_n", options.getTopN() > 0 ? options.getTopN() : documents.size());

            // 调用模型供应商的推理方法
            // 注意：这里需要根据实际的模型供应商实现进行调整
            // 不同的供应商可能有不同的 API 格式
            var modelInput = new ModelInput();
            modelInput.setPrompt(generateRerankPrompt(query, documents));
            modelInput.setParameters(request);

            var response = provider.infer(modelName, modelInput, request).block();
            if (response == null || response.getOutput() == null) {
                throw new RuntimeException("重排序模型返回空结果");
            }

            // 解析响应
            return parseProviderResponse(response.getOutput(), documents);

        } catch (Exception e) {
            log.error("使用 LLM Provider 重排序失败: {}", e.getMessage(), e);
            // 失败时返回默认排序
            return createDefaultResults(documents);
        }
    }

    /**
     * 生成重排序提示
     */
    private String generateRerankPrompt(String query, List<String> documents) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("请根据与查询的相关性对以下文档进行排序，返回排序后的文档索引（从0开始）：\n");
        prompt.append("查询：").append(query).append("\n\n");
        prompt.append("文档：\n");
        for (int i = 0; i < documents.size(); i++) {
            prompt.append(i).append(". ").append(truncateText(documents.get(i), 500)).append("\n");
        }
        prompt.append("\n请返回排序后的文档索引，按相关性从高到低排列，用逗号分隔，例如：2,0,1");
        return prompt.toString();
    }

    /**
     * 解析供应商响应
     */
    private List<RerankResult> parseProviderResponse(String output, List<String> documents) {
        try {
            // 解析模型输出，提取排序结果
            // 这里假设模型返回的是逗号分隔的索引列表
            String[] indices = output.replaceAll("[^0-9,]", "").split(",");
            
            List<RerankResult> results = new ArrayList<>();
            for (int i = 0; i < indices.length; i++) {
                try {
                    int docIndex = Integer.parseInt(indices[i].trim());
                    if (docIndex >= 0 && docIndex < documents.size()) {
                        RerankResult result = new RerankResult(docIndex, documents.get(docIndex), 1.0 - (i / (double) indices.length));
                        results.add(result);
                    }
                } catch (NumberFormatException e) {
                    log.warn("解析文档索引失败: {}", indices[i]);
                }
            }

            // 如果解析失败，返回默认排序
            if (results.isEmpty()) {
                return createDefaultResults(documents);
            }

            return results;

        } catch (Exception e) {
            log.error("解析供应商响应失败: {}", e.getMessage(), e);
            return createDefaultResults(documents);
        }
    }

    /**
     * 创建默认排序结果（按文档长度）
     */
    private List<RerankResult> createDefaultResults(List<String> documents) {
        List<RerankResult> results = new ArrayList<>();
        for (int i = 0; i < documents.size(); i++) {
            // 使用负的索引作为默认分数，保持原始顺序
            results.add(new RerankResult(i, documents.get(i), -(double) i));
        }
        return results;
    }

    /**
     * 生成缓存键
     */
    private String generateCacheKey(String query, List<String> documents) {
        StringBuilder sb = new StringBuilder();
        sb.append(query.hashCode());
        sb.append(":");
        for (String doc : documents) {
            sb.append(doc.hashCode());
            sb.append(",");
        }
        return Integer.toHexString(sb.hashCode());
    }

    /**
     * 截断文本
     */
    private String truncateText(String text, int maxLength) {
        if (text == null) {
            return "";
        }
        if (text.length() <= maxLength) {
            return text;
        }
        return text.substring(0, maxLength);
    }

    @Override
    public boolean healthCheck() {
        try {
            // 使用 LLM Provider 进行健康检查
            if (modelProviderManager != null) {
                // 获取所有可用的模型供应商
                Map<String, ModelProvider> allProviders = modelProviderManager.getAllProviders().block();
                if (allProviders != null && !allProviders.isEmpty()) {
                    // 检查第一个供应商的健康状态
                    ModelProvider provider = allProviders.values().iterator().next();
                    boolean healthy = provider.healthCheck().block();
                    log.debug("Qwen3 重排序服务健康检查: {}", healthy ? "正常" : "异常");
                    return healthy;
                }
            }

            log.warn("没有可用的模型供应商，健康检查失败");
            return false;

        } catch (Exception e) {
            log.warn("Qwen3 重排序服务健康检查失败: {}", e.getMessage());
            return false;
        }
    }

    @Override
    public String getModelName() {
        return modelName;
    }

    @Override
    public String getServiceType() {
        return "qwen3";
    }

    /**
     * 设置模型供应商管理器
     * @param modelProviderManager 模型供应商管理器
     */
    public void setModelProviderManager(ModelProviderManager modelProviderManager) {
        this.modelProviderManager = modelProviderManager;
    }

    @Override
    public boolean isAvailable() {
        return available;
    }

    @Override
    public void close() {
        log.info("关闭 Qwen3 重排序服务");
        cache.clear();
    }

    /**
     * 获取缓存统计信息
     */
    public Map<String, Object> getCacheStats() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("size", cache.size());
        stats.put("available", available);
        stats.put("model", modelName);
        return stats;
    }

    /**
     * 清空缓存
     */
    public void clearCache() {
        cache.clear();
        log.info("缓存已清空");
    }
}
