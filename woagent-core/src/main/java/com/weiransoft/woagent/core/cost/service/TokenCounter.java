package com.weiransoft.woagent.core.cost.service;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingRegistry;
import com.knuddels.jtokkit.api.EncodingType;
import com.knuddels.jtokkit.api.ModelType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Token 计数器
 * 使用 jtokkit 库提供精确的 token 计数功能
 * 
 * 功能特性：
 * - 使用 OpenAI 官方的 tiktoken 算法进行精确 token 计数
 * - 支持多种模型的编码方式（cl100k_base, p50k_base, r50k_base）
 * - 线程安全，使用缓存提高性能
 * - 支持中英文混合文本的准确计数
 */
@Component
public class TokenCounter {

    private static final Logger logger = LoggerFactory.getLogger(TokenCounter.class);

    /**
     * 编码注册表
     */
    private EncodingRegistry registry;

    /**
     * 模型到编码类型的映射缓存
     */
    private final Map<String, EncodingType> modelEncodingCache = new ConcurrentHashMap<>();

    /**
     * 编码实例缓存
     */
    private final Map<EncodingType, Encoding> encodingCache = new ConcurrentHashMap<>();

    /**
     * 初始化编码注册表
     */
    @PostConstruct
    public void init() {
        registry = Encodings.newDefaultEncodingRegistry();
        logger.info("TokenCounter 初始化完成，使用 jtokkit 库进行精确 token 计数");
    }

    /**
     * 计算输入文本的 token 数量
     * 
     * 使用精确的 tokenizer 算法计算 token 数量，支持多种模型类型
     * 
     * @param text 输入文本
     * @param modelName 模型名称
     * @return token 数量
     */
    public int countInputTokens(String text, String modelName) {
        if (text == null || text.isEmpty()) {
            return 0;
        }

        try {
            Encoding encoding = getEncodingForModel(modelName);
            int tokenCount = encoding.countTokens(text);
            
            logger.debug("输入文本 token 计数完成: model={}, textLength={}, tokenCount={}", 
                modelName, text.length(), tokenCount);
            
            return tokenCount;
        } catch (Exception e) {
            logger.error("计算输入 token 失败，使用估算方法: model={}, error={}", 
                modelName, e.getMessage());
            return estimateTokens(text, modelName);
        }
    }

    /**
     * 计算输出文本的 token 数量
     * 
     * 使用精确的 tokenizer 算法计算 token 数量，支持多种模型类型
     * 
     * @param text 输出文本
     * @param modelName 模型名称
     * @return token 数量
     */
    public int countOutputTokens(String text, String modelName) {
        if (text == null || text.isEmpty()) {
            return 0;
        }

        try {
            Encoding encoding = getEncodingForModel(modelName);
            int tokenCount = encoding.countTokens(text);
            
            logger.debug("输出文本 token 计数完成: model={}, textLength={}, tokenCount={}", 
                modelName, text.length(), tokenCount);
            
            return tokenCount;
        } catch (Exception e) {
            logger.error("计算输出 token 失败，使用估算方法: model={}, error={}", 
                modelName, e.getMessage());
            return estimateTokens(text, modelName);
        }
    }

    /**
     * 根据模型名称获取对应的编码类型
     * 
     * 编码类型说明：
     * - cl100k_base: 用于 GPT-4, GPT-3.5-turbo, text-embedding-ada-002
     * - p50k_base: 用于 GPT-3 (davinci, curie, babbage, ada)
     * - r50k_base: 用于 GPT-3 (davinci, curie, babbage, ada) 的旧版本
     * 
     * @param modelName 模型名称
     * @return 编码实例
     */
    private Encoding getEncodingForModel(String modelName) {
        if (modelName == null || modelName.isEmpty()) {
            return getEncoding(EncodingType.CL100K_BASE);
        }

        String normalizedName = modelName.toLowerCase();
        
        EncodingType encodingType = modelEncodingCache.computeIfAbsent(normalizedName, name -> {
            if (name.contains("gpt-4") || name.contains("gpt-4o") || name.contains("gpt-4-turbo")) {
                return EncodingType.CL100K_BASE;
            } else if (name.contains("gpt-3.5") || name.contains("gpt-35")) {
                return EncodingType.CL100K_BASE;
            } else if (name.contains("text-embedding")) {
                return EncodingType.CL100K_BASE;
            } else if (name.contains("claude")) {
                return EncodingType.CL100K_BASE;
            } else if (name.contains("gemini")) {
                return EncodingType.CL100K_BASE;
            } else if (name.contains("glm")) {
                return EncodingType.CL100K_BASE;
            } else if (name.contains("kimi") || name.contains("moonshot")) {
                return EncodingType.CL100K_BASE;
            } else if (name.contains("minimax")) {
                return EncodingType.CL100K_BASE;
            } else if (name.contains("llama")) {
                return EncodingType.CL100K_BASE;
            } else if (name.contains("davinci") || name.contains("curie") || 
                       name.contains("babbage") || name.contains("ada")) {
                return EncodingType.P50K_BASE;
            } else {
                logger.warn("未知模型类型，使用默认编码 cl100k_base: {}", modelName);
                return EncodingType.CL100K_BASE;
            }
        });

        return getEncoding(encodingType);
    }

    /**
     * 获取编码实例（带缓存）
     * 
     * @param encodingType 编码类型
     * @return 编码实例
     */
    private Encoding getEncoding(EncodingType encodingType) {
        return encodingCache.computeIfAbsent(encodingType, type -> {
            Encoding encoding = registry.getEncoding(type);
            logger.debug("加载编码类型: {}", type);
            return encoding;
        });
    }

    /**
     * Token 计数的备用估算方法
     * 
     * 当精确计数失败时使用基于字符长度的估算
     * 这是一个降级方案，确保系统在异常情况下仍能工作
     * 
     * @param text 文本内容
     * @param modelName 模型名称
     * @return 估算的 token 数量
     */
    private int estimateTokens(String text, String modelName) {
        if (text == null || text.isEmpty()) {
            return 0;
        }

        double tokenRatio = getTokenRatio(modelName);
        int estimatedTokens = (int) Math.ceil(text.length() / tokenRatio);
        
        logger.warn("使用估算方法计算 token: model={}, ratio={}, estimated={}", 
            modelName, tokenRatio, estimatedTokens);
        
        return estimatedTokens;
    }

    /**
     * 根据模型名称获取 token 与字符的比率（用于估算）
     * 
     * 注意：这只是备用估算方法，精确计数应使用 jtokkit
     * 
     * @param modelName 模型名称
     * @return token 与字符的比率
     */
    private double getTokenRatio(String modelName) {
        if (modelName == null) {
            return 4.0;
        }

        String normalizedName = modelName.toLowerCase();
        
        if (normalizedName.contains("gpt-4")) {
            return 3.5;
        } else if (normalizedName.contains("gpt-3.5")) {
            return 4.0;
        } else if (normalizedName.contains("claude")) {
            return 3.8;
        } else if (normalizedName.contains("llama")) {
            return 4.2;
        } else {
            return 4.0;
        }
    }

    /**
     * 获取编码类型信息
     * 
     * @param modelName 模型名称
     * @return 编码类型名称
     */
    public String getEncodingTypeName(String modelName) {
        if (modelName == null || modelName.isEmpty()) {
            return EncodingType.CL100K_BASE.getName();
        }

        EncodingType encodingType = modelEncodingCache.get(modelName.toLowerCase());
        return encodingType != null ? encodingType.getName() : EncodingType.CL100K_BASE.getName();
    }

    /**
     * 清除缓存
     * 
     * 用于测试或重新加载编码配置
     */
    public void clearCache() {
        modelEncodingCache.clear();
        encodingCache.clear();
        logger.info("TokenCounter 缓存已清除");
    }
}
