package com.weiransoft.woagent.core.llm.cache;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.stats.CacheStats;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.TimeUnit;

/**
 * LLM 响应缓存管理器
 * 缓存 LLM 响应以减少重复调用，降低成本
 *
 * 功能：
 * - 基于 Prompt 哈希的缓存
 * - 可配置的缓存大小和过期时间
 * - 缓存统计和监控
 * - 自动淘汰策略（LRU）
 *
 * 预期收益：
 * - 命中率 30% 时可节省 30% 的 LLM 调用成本
 * - 减少响应延迟
 * - 降低 API 限流风险
 */
@Component
public class LLMResponseCache {

    private static final Logger logger = LoggerFactory.getLogger(LLMResponseCache.class);

    /**
     * 缓存最大条目数
     */
    @Value("${woagent.llm.cache.max-size:10000}")
    private int maxSize;

    /**
     * 缓存过期时间（小时）
     */
    @Value("${woagent.llm.cache.expire-hours:24}")
    private int expireHours;

    /**
     * 是否启用缓存
     */
    @Value("${woagent.llm.cache.enabled:true}")
    private boolean enabled;

    /**
     * Caffeine 缓存实例
     */
    private Cache<String, CachedResponse> cache;

    /**
     * 初始化缓存
     */
    @PostConstruct
    public void init() {
        cache = Caffeine.newBuilder()
            .maximumSize(maxSize)
            .expireAfterWrite(expireHours, TimeUnit.HOURS)
            .recordStats() // 启用统计
            .build();

        logger.info("LLM 响应缓存已初始化 (最大条目: {}, 过期时间: {}小时, 启用: {})",
            maxSize, expireHours, enabled);
    }

    /**
     * 获取缓存的响应
     *
     * @param systemPrompt 系统提示词
     * @param userInput 用户输入
     * @return 缓存的响应，如果不存在则返回 null
     */
    public String get(String systemPrompt, String userInput) {
        if (!enabled) {
            return null;
        }

        String key = generateKey(systemPrompt, userInput);
        CachedResponse cached = cache.getIfPresent(key);

        if (cached != null) {
            logger.debug("缓存命中: key={}", key.substring(0, Math.min(16, key.length())));
            return cached.getResponse();
        }

        logger.debug("缓存未命中: key={}", key.substring(0, Math.min(16, key.length())));
        return null;
    }

    /**
     * 存储响应到缓存
     *
     * @param systemPrompt 系统提示词
     * @param userInput 用户输入
     * @param response LLM 响应
     */
    public void put(String systemPrompt, String userInput, String response) {
        if (!enabled || response == null) {
            return;
        }

        String key = generateKey(systemPrompt, userInput);
        CachedResponse cached = new CachedResponse(response, System.currentTimeMillis());
        cache.put(key, cached);

        logger.debug("响应已缓存: key={}, 响应长度={}",
            key.substring(0, Math.min(16, key.length())),
            response.length());
    }

    /**
     * 清除缓存
     */
    public void clear() {
        cache.invalidateAll();
        // 重新创建缓存实例以重置统计信息
        cache = Caffeine.newBuilder()
            .maximumSize(maxSize)
            .expireAfterWrite(expireHours, TimeUnit.HOURS)
            .recordStats()
            .build();
        logger.info("LLM 响应缓存已清除并重建");
    }

    /**
     * 清除特定条目
     *
     * @param systemPrompt 系统提示词
     * @param userInput 用户输入
     */
    public void invalidate(String systemPrompt, String userInput) {
        String key = generateKey(systemPrompt, userInput);
        cache.invalidate(key);
        logger.debug("缓存条目已失效: key={}", key.substring(0, Math.min(16, key.length())));
    }

    /**
     * 触发 Caffeine 缓存的延迟维护操作
     * Caffeine 的淘汰和过期清理通常是异步进行的，调用此方法可以同步触发，
     * 便于测试和需要立即看到淘汰/过期结果的场景
     */
    public void cleanUp() {
        cache.cleanUp();
    }

    /**
     * 获取缓存统计信息
     *
     * @return 缓存统计
     */
    public CacheStatistics getStatistics() {
        CacheStats stats = cache.stats();
        long size = cache.estimatedSize();

        return new CacheStatistics(
            size,
            stats.hitCount(),
            stats.missCount(),
            stats.hitRate(),
            stats.evictionCount()
        );
    }

    /**
     * 生成缓存键
     * 使用 SHA-256 哈希确保键的唯一性和固定长度
     *
     * @param systemPrompt 系统提示词
     * @param userInput 用户输入
     * @return 缓存键
     */
    private String generateKey(String systemPrompt, String userInput) {
        String combined = (systemPrompt != null ? systemPrompt : "") + "|" + (userInput != null ? userInput : "");

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(combined.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            logger.error("SHA-256 算法不可用", e);
            // 降级到简单哈希
            return String.valueOf(combined.hashCode());
        }
    }

    /**
     * 缓存的响应
     */
    private static class CachedResponse {
        private final String response;
        private final long timestamp;

        public CachedResponse(String response, long timestamp) {
            this.response = response;
            this.timestamp = timestamp;
        }

        public String getResponse() {
            return response;
        }

        /**
         * 获取响应缓存时间戳（毫秒）
         * 公开 API，外部消费者可通过此方法计算缓存有效期与新鲜度
         *
         * @return 缓存写入时间戳
         */
        @SuppressWarnings("unused") // 公共 API，供外部消费者使用
        public long getTimestamp() {
            return timestamp;
        }
    }

    /**
     * 缓存统计信息
     */
    public static class CacheStatistics {
        private final long size;
        private final long hitCount;
        private final long missCount;
        private final double hitRate;
        private final long evictionCount;

        public CacheStatistics(long size, long hitCount, long missCount, double hitRate, long evictionCount) {
            this.size = size;
            this.hitCount = hitCount;
            this.missCount = missCount;
            this.hitRate = hitRate;
            this.evictionCount = evictionCount;
        }

        public long getSize() {
            return size;
        }

        public long getHitCount() {
            return hitCount;
        }

        public long getMissCount() {
            return missCount;
        }

        public double getHitRate() {
            return hitRate;
        }

        public long getEvictionCount() {
            return evictionCount;
        }

        @Override
        public String toString() {
            return String.format(
                "CacheStatistics{size=%d, hits=%d, misses=%d, hitRate=%.2f%%, evictions=%d}",
                size, hitCount, missCount, hitRate * 100, evictionCount
            );
        }
    }
}
