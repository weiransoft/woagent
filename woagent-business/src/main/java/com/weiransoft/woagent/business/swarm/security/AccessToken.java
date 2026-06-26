package com.weiransoft.woagent.business.swarm.security;

import java.time.Instant;

/**
 * 访问令牌
 * 表示用户的访问令牌
 */
public class AccessToken {

    private final String tokenId;
    private final String tokenValue;
    private final String userId;
    private final Instant expiresAt;
    private final Instant createdAt;

    public AccessToken(String tokenId, String tokenValue, String userId, Instant expiresAt) {
        this.tokenId = tokenId;
        this.tokenValue = tokenValue;
        this.userId = userId;
        this.expiresAt = expiresAt;
        this.createdAt = Instant.now();
    }

    /**
     * 检查是否过期
     */
    public boolean isExpired() {
        return Instant.now().isAfter(expiresAt);
    }

    /**
     * 获取剩余有效时间（秒）
     */
    public long getRemainingSeconds() {
        if (isExpired()) {
            return 0;
        }
        return expiresAt.getEpochSecond() - Instant.now().getEpochSecond();
    }

    // Getters

    public String getTokenId() {
        return tokenId;
    }

    public String getTokenValue() {
        return tokenValue;
    }

    public String getUserId() {
        return userId;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
