package com.weiransoft.woagent.core.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * JWT 工具类
 * 负责生成和解析 JWT Token
 */
@Component
public class JwtTokenProvider {

    private static final Logger logger = LoggerFactory.getLogger(JwtTokenProvider.class);

    @jakarta.annotation.PostConstruct
    public void validateConfiguration() {
        if (jwtSecret == null || jwtSecret.isEmpty()) {
            throw new IllegalStateException(
                "JWT secret is not configured. Please set 'jwt.secret' environment variable or property. " +
                "The secret must be at least " + minSecretLength + " characters long."
            );
        }

        if (jwtSecret.length() < minSecretLength) {
            throw new IllegalStateException(
                "JWT secret is too short. Current length: " + jwtSecret.length() +
                ", minimum required: " + minSecretLength + " characters."
            );
        }

        logger.info("JWT Token Provider initialized successfully with secret length: {}", jwtSecret.length());
    }

    @Value("${jwt.secret:}")
    private String jwtSecret;

    @Value("${jwt.expiration:86400000}")
    private long jwtExpirationMs;

    @Value("${jwt.secret.min-length:32}")
    private int minSecretLength;

    /**
     * 生成 JWT Token
     * 
     * @param userId 用户ID
     * @param username 用户名
     * @param roles 用户角色
     * @return JWT Token
     * @throws IllegalArgumentException 当参数无效时
     */
    public String generateToken(String userId, String username, String... roles) {
        if (userId == null || userId.isEmpty()) {
            throw new IllegalArgumentException("User ID cannot be null or empty");
        }
        if (username == null || username.isEmpty()) {
            throw new IllegalArgumentException("Username cannot be null or empty");
        }
        
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("roles", roles);
        
        Date now = new Date();
        Date expiryDate = new Date(now.getTime() + jwtExpirationMs);

        return Jwts.builder()
                .claims(claims)
                .subject(username)
                .issuedAt(now)
                .expiration(expiryDate)
                .id(UUID.randomUUID().toString()) // 添加唯一 ID 确保每个 token 不同
                .signWith(getSigningKey())
                .compact();
    }

    /**
     * 从 Token 中获取用户名
     * 
     * @param token JWT Token
     * @return 用户名
     */
    public String getUsernameFromToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        
        return claims.getSubject();
    }

    /**
     * 从 Token 中获取用户ID
     * 
     * @param token JWT Token
     * @return 用户ID
     */
    public String getUserIdFromToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        
        return claims.get("userId", String.class);
    }

    /**
     * 从 Token 中获取用户角色
     * 
     * @param token JWT Token
     * @return 用户角色数组
     */
    public String[] getRolesFromToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload();
        
        Object rolesObj = claims.get("roles");
        if (rolesObj == null) {
            return new String[0];
        }
        
        if (rolesObj instanceof String[]) {
            return (String[]) rolesObj;
        }
        
        if (rolesObj instanceof java.util.List) {
            java.util.List<?> list = (java.util.List<?>) rolesObj;
            return list.toArray(new String[0]);
        }
        
        return new String[0];
    }

    /**
     * 验证 Token 是否有效
     * 
     * @param token JWT Token
     * @return 是否有效
     */
    public boolean validateToken(String token) {
        try {
            Jwts.parser()
                    .verifyWith(getSigningKey())
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (Exception e) {
            logger.error("JWT Token 验证失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 获取签名密钥
     *
     * @return 签名密钥
     */
    private SecretKey getSigningKey() {
        byte[] keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }

    /**
     * 获取 Token 过期时间
     * 
     * @return 过期时间（毫秒）
     */
    public long getExpirationTime() {
        return jwtExpirationMs;
    }
}
