package com.weiransoft.woagent.core.prompt;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Prompt 缓存管理器
 * 基于 Caffeine 实现高性能 Prompt 缓存
 * 
 * 功能特性：
 * - 基于 SHA256 哈希的缓存键生成
 * - LRU 淘汰机制
 * - TTL 过期支持
 * - 命中率统计
 */
@Component
public class PromptCache {

    private static final Logger log = LoggerFactory.getLogger(PromptCache.class);

    /**
     * 默认缓存最大容量
     */
    private static final int DEFAULT_MAX_SIZE = 1000;

    /**
     * 默认 TTL（分钟）
     */
    private static final int DEFAULT_TTL_MINUTES = 60;

    /**
     * 缓存实例
     */
    private final Cache<String, CacheEntry> cache;

    /**
     * 缓存统计信息
     */
    private final Map<String, CacheStats> statsMap = new ConcurrentHashMap<>();

    /**
     * 缓存配置
     */
    private final CacheConfig config;

    /**
     * 默认构造函数
     */
    public PromptCache() {
        this(new CacheConfig());
    }

    /**
     * 带配置的构造函数
     * @param config 缓存配置
     */
    public PromptCache(CacheConfig config) {
        this.config = config;
        this.cache = Caffeine.newBuilder()
                .maximumSize(config.getMaxSize())
                .expireAfterWrite(config.getTtlMinutes(), TimeUnit.MINUTES)
                .recordStats()
                .build();
        log.info("PromptCache 初始化完成, maxSize={}, ttlMinutes={}", 
                config.getMaxSize(), config.getTtlMinutes());
    }

    /**
     * 生成缓存键
     * 基于 workspace_dir、model_name、user_message、task_type 生成 SHA256 哈希
     * 
     * @param workspaceDir 工作空间目录
     * @param modelName 模型名称
     * @param userMessage 用户消息
     * @param taskType 任务类型
     * @return SHA256 哈希缓存键
     */
    public String generateCacheKey(String workspaceDir, String modelName, 
                                    String userMessage, TaskType taskType) {
        StringBuilder sb = new StringBuilder();
        sb.append(nullToEmpty(workspaceDir)).append("|");
        sb.append(nullToEmpty(modelName)).append("|");
        sb.append(nullToEmpty(userMessage)).append("|");
        sb.append(taskType != null ? taskType.name() : "UNKNOWN");
        
        return sha256Hash(sb.toString());
    }

    /**
     * 生成缓存键（简化版本）
     * 
     * @param context 上下文字符串
     * @return SHA256 哈希缓存键
     */
    public String generateCacheKey(String context) {
        return sha256Hash(context);
    }

    /**
     * 获取缓存的 Prompt
     * 
     * @param cacheKey 缓存键
     * @return 缓存条目（如果存在）
     */
    public Optional<CacheEntry> get(String cacheKey) {
        CacheEntry entry = cache.getIfPresent(cacheKey);
        if (entry != null) {
            entry.incrementHitCount();
            log.debug("缓存命中: key={}, hitCount={}", cacheKey, entry.getHitCount());
            return Optional.of(entry);
        }
        log.debug("缓存未命中: key={}", cacheKey);
        return Optional.empty();
    }

    /**
     * 存入 Prompt 到缓存
     * 
     * @param cacheKey 缓存键
     * @param prompt Prompt 内容
     * @param tokenCount Token 数量
     */
    public void put(String cacheKey, String prompt, int tokenCount) {
        CacheEntry entry = new CacheEntry(prompt, tokenCount);
        cache.put(cacheKey, entry);
        log.debug("缓存存入: key={}, tokenCount={}", cacheKey, tokenCount);
    }

    /**
     * 存入 Prompt 到缓存（带元数据）
     * 
     * @param cacheKey 缓存键
     * @param prompt Prompt 内容
     * @param tokenCount Token 数量
     * @param metadata 元数据
     */
    public void put(String cacheKey, String prompt, int tokenCount, Map<String, Object> metadata) {
        CacheEntry entry = new CacheEntry(prompt, tokenCount, metadata);
        cache.put(cacheKey, entry);
        log.debug("缓存存入: key={}, tokenCount={}, metadata={}", cacheKey, tokenCount, metadata);
    }

    /**
     * 移除缓存条目
     * 
     * @param cacheKey 缓存键
     */
    public void invalidate(String cacheKey) {
        cache.invalidate(cacheKey);
        log.debug("缓存移除: key={}", cacheKey);
    }

    /**
     * 清空所有缓存
     */
    public void invalidateAll() {
        cache.invalidateAll();
        log.info("缓存已清空");
    }

    /**
     * 获取缓存统计信息
     * 
     * @return 缓存统计
     */
    public CacheStats getStats() {
        return cache.stats();
    }

    /**
     * 获取命中率
     * 
     * @return 命中率（0.0-1.0）
     */
    public double getHitRate() {
        CacheStats stats = cache.stats();
        long total = stats.hitCount() + stats.missCount();
        if (total == 0) {
            return 0.0;
        }
        return (double) stats.hitCount() / total;
    }

    /**
     * 获取缓存大小
     * 
     * @return 当前缓存条目数
     */
    public long size() {
        return cache.estimatedSize();
    }

    /**
     * 检查缓存是否包含指定键
     * 
     * @param cacheKey 缓存键
     * @return 是否包含
     */
    public boolean containsKey(String cacheKey) {
        return cache.getIfPresent(cacheKey) != null;
    }

    /**
     * 清理过期条目
     */
    public void cleanUp() {
        cache.cleanUp();
        log.debug("缓存清理完成");
    }

    /**
     * SHA256 哈希
     * 
     * @param input 输入字符串
     * @return SHA256 哈希值（十六进制）
     */
    private String sha256Hash(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 是 Java 标准算法，不应该发生
            throw new RuntimeException("SHA-256 算法不可用", e);
        }
    }

    /**
     * 空值转空字符串
     */
    private String nullToEmpty(String str) {
        return str == null ? "" : str;
    }

    /**
     * 缓存条目
     */
    public static class CacheEntry {
        private final String prompt;
        private final int tokenCount;
        private final Map<String, Object> metadata;
        private final long createdAt;
        private int hitCount;

        public CacheEntry(String prompt, int tokenCount) {
            this(prompt, tokenCount, new ConcurrentHashMap<>());
        }

        public CacheEntry(String prompt, int tokenCount, Map<String, Object> metadata) {
            this.prompt = prompt;
            this.tokenCount = tokenCount;
            this.metadata = metadata != null ? new ConcurrentHashMap<>(metadata) : new ConcurrentHashMap<>();
            this.createdAt = System.currentTimeMillis();
            this.hitCount = 0;
        }

        public String getPrompt() {
            return prompt;
        }

        public int getTokenCount() {
            return tokenCount;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public long getCreatedAt() {
            return createdAt;
        }

        public int getHitCount() {
            return hitCount;
        }

        public void incrementHitCount() {
            this.hitCount++;
        }

        /**
         * 检查是否过期
         * @param ttlMinutes TTL（分钟）
         * @return 是否过期
         */
        public boolean isExpired(int ttlMinutes) {
            long elapsedMinutes = (System.currentTimeMillis() - createdAt) / (60 * 1000);
            return elapsedMinutes > ttlMinutes;
        }
    }

    /**
     * 缓存配置
     */
    public static class CacheConfig {
        private int maxSize = DEFAULT_MAX_SIZE;
        private int ttlMinutes = DEFAULT_TTL_MINUTES;

        public int getMaxSize() {
            return maxSize;
        }

        public void setMaxSize(int maxSize) {
            this.maxSize = maxSize;
        }

        public int getTtlMinutes() {
            return ttlMinutes;
        }

        public void setTtlMinutes(int ttlMinutes) {
            this.ttlMinutes = ttlMinutes;
        }
    }
}
