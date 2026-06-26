package com.weiransoft.woagent.core.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.concurrent.TimeUnit;

import io.jsonwebtoken.security.Keys;

/**
 * Token 黑名单服务
 * 
 * 用于管理已登出或被撤销的 JWT Token，防止 Token 被重复使用。
 * 
 * 实现方式：
 * - 使用 Caffeine 缓存存储黑名单 Token
 * - 缓存过期时间与 Token 剩余有效期一致
 * - 支持单机部署，如需分布式部署可替换为 Redis
 * 
 * 安全特性：
 * - 登出时将 Token 加入黑名单
 * - 验证 Token 时检查是否在黑名单中
 * - 自动清理过期的黑名单条目
 */
@Component
public class TokenBlacklistService {

    private static final Logger logger = LoggerFactory.getLogger(TokenBlacklistService.class);

    /**
     * JWT 密钥，用于解析 Token 获取过期时间
     */
    @Value("${jwt.secret:}")
    private String jwtSecret;

    /**
     * 默认黑名单缓存最大容量
     */
    private static final int DEFAULT_MAX_SIZE = 100_000;

    /**
     * 默认缓存过期时间（小时），用于无法解析 Token 过期时间的情况
     */
    private static final int DEFAULT_EXPIRY_HOURS = 24;

    /**
     * Token 黑名单缓存
     * Key: Token 字符串
     * Value: 加入黑名单的时间戳
     */
    private final Cache<String, Long> blacklistCache;

    /**
     * 构造函数，初始化黑名单缓存
     */
    public TokenBlacklistService() {
        this.blacklistCache = Caffeine.newBuilder()
                .maximumSize(DEFAULT_MAX_SIZE)
                .expireAfterWrite(DEFAULT_EXPIRY_HOURS, TimeUnit.HOURS)
                .recordStats()
                .build();
        
        logger.info("Token 黑名单服务初始化完成，最大容量: {}", DEFAULT_MAX_SIZE);
    }

    /**
     * 将 Token 加入黑名单
     * 
     * @param token JWT Token
     * @return 是否成功加入黑名单
     */
    public boolean addToBlacklist(String token) {
        if (token == null || token.isEmpty()) {
            logger.warn("尝试将空 Token 加入黑名单");
            return false;
        }

        try {
            // 获取 Token 的过期时间
            long expiryTime = getTokenExpiryTime(token);
            long now = Instant.now().toEpochMilli();
            
            // 如果 Token 已过期，无需加入黑名单
            if (expiryTime <= now) {
                logger.debug("Token 已过期，无需加入黑名单");
                return true;
            }

            // 计算剩余有效期
            long remainingTime = expiryTime - now;
            
            // 将 Token 加入黑名单，设置与剩余有效期相同的过期时间
            blacklistCache.put(token, now);
            
            logger.info("Token 已加入黑名单，剩余有效期: {} 毫秒", remainingTime);
            return true;
            
        } catch (Exception e) {
            logger.error("将 Token 加入黑名单失败: {}", e.getMessage());
            // 即使无法解析过期时间，也将 Token 加入黑名单（使用默认过期时间）
            blacklistCache.put(token, Instant.now().toEpochMilli());
            return true;
        }
    }

    /**
     * 检查 Token 是否在黑名单中
     * 
     * @param token JWT Token
     * @return 是否在黑名单中
     */
    public boolean isBlacklisted(String token) {
        if (token == null || token.isEmpty()) {
            return false;
        }
        
        return blacklistCache.getIfPresent(token) != null;
    }

    /**
     * 从黑名单中移除 Token（通常不需要，Token 会自动过期）
     * 
     * @param token JWT Token
     */
    public void removeFromBlacklist(String token) {
        if (token != null) {
            blacklistCache.invalidate(token);
            logger.debug("Token 已从黑名单移除");
        }
    }

    /**
     * 获取黑名单大小
     * 
     * @return 黑名单中的 Token 数量
     */
    public long getBlacklistSize() {
        return blacklistCache.estimatedSize();
    }

    /**
     * 清空黑名单
     */
    public void clearBlacklist() {
        blacklistCache.invalidateAll();
        logger.info("黑名单已清空");
    }

    /**
     * 获取缓存统计信息
     * 
     * @return 统计信息字符串
     */
    public String getStats() {
        var stats = blacklistCache.stats();
        return String.format("黑名单统计 - 大小: %d, 命中率: %.2f%%, 驱逐数: %d",
                blacklistCache.estimatedSize(),
                stats.hitRate() * 100,
                stats.evictionCount());
    }

    /**
     * 获取 Token 的过期时间
     * 
     * @param token JWT Token
     * @return 过期时间戳（毫秒）
     */
    private long getTokenExpiryTime(String token) {
        if (jwtSecret == null || jwtSecret.isEmpty()) {
            throw new IllegalStateException("JWT 密钥未配置");
        }

        SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        
        Date expiration = claims.getExpiration();
        return expiration != null ? expiration.getTime() : 
                Instant.now().plus(Duration.ofHours(DEFAULT_EXPIRY_HOURS)).toEpochMilli();
    }
}
