package com.weiransoft.woagent.core.memory;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.Map;

/**
 * 本地嵌入服务实现
 * 改进的哈希方法生成嵌入向量
 * 注意：这是一个改进的实现，生产环境应使用专业的嵌入模型如Sentence-BERT
 */
@Component
public class LocalEmbeddingService implements EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(LocalEmbeddingService.class);

    /**
     * 默认嵌入维度
     */
    private static final int DEFAULT_DIMENSION = 384;

    /**
     * 随机数生成器（用于初始化权重）
     */
    private final Random random = new Random(42);

    /**
     * 权重矩阵（用于将哈希值映射到嵌入空间）
     */
    private final float[][] weights;

    /**
     * 嵌入缓存
     * 键：文本内容的哈希值
     * 值：缓存条目（嵌入向量和访问时间）
     */
    private final ConcurrentHashMap<String, CacheEntry> embeddingCache;

    /**
     * 缓存最大大小
     */
    private static final int CACHE_MAX_SIZE = 10000;

    /**
     * 缓存条目
     */
    private static class CacheEntry {
        final float[] embedding;
        final AtomicLong lastAccessed;

        CacheEntry(float[] embedding) {
            this.embedding = embedding;
            this.lastAccessed = new AtomicLong(System.currentTimeMillis());
        }
    }

    public LocalEmbeddingService() {
        // 初始化权重矩阵
        this.weights = new float[256][DEFAULT_DIMENSION];
        for (int i = 0; i < 256; i++) {
            for (int j = 0; j < DEFAULT_DIMENSION; j++) {
                weights[i][j] = (random.nextFloat() - 0.5f) * 0.1f;
            }
        }

        // 初始化嵌入缓存
        this.embeddingCache = new ConcurrentHashMap<>();
        log.info("本地嵌入服务初始化完成, 维度={}, 缓存大小={}", DEFAULT_DIMENSION, CACHE_MAX_SIZE);
    }

    @Override
    public float[] generateEmbedding(String text) {
        if (text == null || text.isEmpty()) {
            return new float[DEFAULT_DIMENSION];
        }

        // 生成文本的哈希值作为缓存键
        String cacheKey = generateCacheKey(text);

        // 检查缓存
        CacheEntry cachedEntry = embeddingCache.get(cacheKey);
        if (cachedEntry != null) {
            // 更新访问时间
            cachedEntry.lastAccessed.set(System.currentTimeMillis());
            log.debug("使用缓存的嵌入向量, 键={}", cacheKey);
            return cachedEntry.embedding;
        }

        // 缓存未命中，生成新的嵌入
        float[] embedding = new float[DEFAULT_DIMENSION];
        
        try {
            // 分词处理
            String[] words = text.toLowerCase().split("\\s+");
            
            // 为每个词生成哈希并累加
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            
            for (String word : words) {
                if (!word.isEmpty()) {
                    byte[] wordHash = digest.digest(word.getBytes(StandardCharsets.UTF_8));
                    
                    // 为每个词的哈希值分配权重
                    float wordWeight = 1.0f / words.length;
                    
                    // 使用哈希值和权重矩阵生成嵌入
                    for (byte b : wordHash) {
                        int idx = b & 0xFF;
                        for (int j = 0; j < DEFAULT_DIMENSION; j++) {
                            embedding[j] += weights[idx][j] * wordWeight;
                        }
                    }
                }
            }
            
            // 归一化
            normalize(embedding);
            
            // 添加到缓存
            embeddingCache.put(cacheKey, new CacheEntry(embedding));
            
            // 检查缓存大小，清理最旧的条目
            if (embeddingCache.size() > CACHE_MAX_SIZE) {
                cleanupCache();
            }
            
        } catch (NoSuchAlgorithmException e) {
            log.error("生成嵌入失败: {}", e.getMessage());
        }
        
        return embedding;
    }

    @Override
    public List<float[]> generateEmbeddings(List<String> texts) {
        List<float[]> embeddings = new ArrayList<>();
        for (String text : texts) {
            embeddings.add(generateEmbedding(text));
        }
        return embeddings;
    }

    @Override
    public int getDimension() {
        return DEFAULT_DIMENSION;
    }

    @Override
    public double similarity(float[] a, float[] b) {
        if (a == null || b == null || a.length != b.length) {
            return 0;
        }
        
        double dotProduct = 0;
        double normA = 0;
        double normB = 0;
        
        for (int i = 0; i < a.length; i++) {
            dotProduct += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        
        if (normA == 0 || normB == 0) {
            return 0;
        }
        
        return dotProduct / (Math.sqrt(normA) * Math.sqrt(normB));
    }

    /**
     * 归一化向量
     */
    private void normalize(float[] vector) {
        float norm = 0;
        for (float v : vector) {
            norm += v * v;
        }
        norm = (float) Math.sqrt(norm);

        if (norm > 0) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] /= norm;
            }
        }
    }

    /**
     * 生成缓存键
     * @param text 文本内容
     * @return 缓存键（文本的哈希值）
     */
    private String generateCacheKey(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                hexString.append(String.format("%02x", b));
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            log.error("生成缓存键失败: {}", e.getMessage());
            return text; // 降级方案
        }
    }

    /**
     * 清理缓存，移除最旧的条目
     */
    private void cleanupCache() {
        int removeCount = embeddingCache.size() - CACHE_MAX_SIZE + 100; // 多清理一些，减少清理频率
        if (removeCount <= 0) {
            return;
        }

        // 按访问时间排序，移除最旧的条目
        List<Map.Entry<String, CacheEntry>> sortedEntries = new ArrayList<>(embeddingCache.entrySet());
        sortedEntries.sort((a, b) -> Long.compare(a.getValue().lastAccessed.get(), b.getValue().lastAccessed.get()));

        for (int i = 0; i < removeCount && i < sortedEntries.size(); i++) {
            String key = sortedEntries.get(i).getKey();
            embeddingCache.remove(key);
        }

        log.debug("缓存清理完成, 移除了 {} 个条目, 当前大小={}", removeCount, embeddingCache.size());
    }

    /**
     * 获取缓存大小
     * @return 缓存大小
     */
    public int getCacheSize() {
        return embeddingCache.size();
    }

    /**
     * 清空缓存
     */
    public void clearCache() {
        embeddingCache.clear();
        log.info("缓存已清空");
    }
}
