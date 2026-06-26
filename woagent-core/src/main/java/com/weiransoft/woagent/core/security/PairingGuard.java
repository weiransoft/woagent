package com.weiransoft.woagent.core.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
     * 配对守卫
     * 管理网关的配对状态
     *
     * 包含以下功能：
     * 1. 生成一次性配对码
     * 2. 验证配对码并生成 bearer token
     * 3. 存储已配对的 token（使用 SHA-256 哈希）
     * 4. 防暴力破解机制（失败尝试限制和锁定）
     * 5. 持久化 token
     */
    public class PairingGuard {

        private static final Logger logger = LoggerFactory.getLogger(PairingGuard.class);

        /**
         * 最大失败配对尝试次数
         */
        private static final int MAX_PAIR_ATTEMPTS = 5;

        /**
         * 锁定持续时间（秒）
         */
        private static final long PAIR_LOCKOUT_SECS = 300; // 5分钟

        /**
         * 密码学安全的随机数生成器
         */
        private static final SecureRandom SECURE_RANDOM = new SecureRandom();

        /**
         * 是否需要配对
         */
        private final boolean requirePairing;

        /**
         * 一次性配对码
         */
        private volatile String pairingCode;

        /**
         * 已配对的 token 哈希集合
         */
        private final Set<String> pairedTokens;

        /**
         * 失败尝试计数
         */
        private volatile int failedAttemptCount;

        /**
         * 锁定到期时间
         */
        private volatile Instant lockoutUntil;

        /**
         * 创建新的配对守卫
         *
         * @param requirePairing 是否需要配对
         * @param existingTokens 现有 token
         */
        public PairingGuard(boolean requirePairing, String[] existingTokens) {
            this.requirePairing = requirePairing;
            this.pairedTokens = new HashSet<>();
            this.failedAttemptCount = 0;
            this.lockoutUntil = null;

            // 加载现有 token
            if (existingTokens != null) {
                for (String token : existingTokens) {
                    if (isTokenHash(token)) {
                        pairedTokens.add(token);
                    } else {
                        pairedTokens.add(hashToken(token));
                    }
                }
            }

            // 如果需要配对且没有 token，生成新的配对码
            if (requirePairing && pairedTokens.isEmpty()) {
                this.pairingCode = generateCode();
                logger.debug("生成新的配对码（前4位：{}****）", pairingCode.substring(0, 4));
            }
        }

    /**
     * 获取配对码
     *
     * @return 配对码，如果不需要配对则返回 null
     */
    public String getPairingCode() {
        return pairingCode;
    }

    /**
     * 生成新的配对码
     *
     * @return 新的配对码
     */
    public String generateNewPairingCode() {
        if (!requirePairing) {
            return null;
        }
        
        String newCode = generateCode();
        this.pairingCode = newCode;
        logger.debug("生成新的配对码: {}", newCode);
        return newCode;
    }

    /**
     * 是否需要配对
     *
     * @return 是否需要配对
     */
    public boolean isRequirePairing() {
        return requirePairing;
    }

    /**
     * 尝试配对
     *
     * @param code 配对码
     * @return 成功返回 bearer token，失败返回 null，锁定返回错误信息
     */
    public PairingResult tryPair(String code) {
        // 检查是否锁定（全局锁定机制）
        if (lockoutUntil != null) {
            long elapsed = Instant.now().getEpochSecond() - lockoutUntil.getEpochSecond();
            if (elapsed < PAIR_LOCKOUT_SECS) {
                return PairingResult.locked(PAIR_LOCKOUT_SECS - elapsed);
            } else {
                // 锁定已到期，重置失败计数
                lockoutUntil = null;
                failedAttemptCount = 0;
            }
        }

        // 检查配对码
        if (pairingCode != null && constantTimeEq(code.trim(), pairingCode.trim())) {
            // 重置失败尝试
            failedAttemptCount = 0;

            // 生成 token
            String token = generateToken();
            pairedTokens.add(hashToken(token));

            // 生成新的配对码，允许继续配对其他设备
            String newPairingCode = generateCode();
            this.pairingCode = newPairingCode;
            logger.info("配对成功，已生成 token 并刷新配对码（前4位：{}****）", newPairingCode.substring(0, 4));
            logger.info("========================================");
            logger.info("新的配对码（前4位：{}****）", newPairingCode.substring(0, 4));
            logger.info("可以继续配对其他设备");
            logger.info("========================================");

            return PairingResult.success(token);
        }

        // 增加失败尝试计数
        failedAttemptCount++;
        if (failedAttemptCount >= MAX_PAIR_ATTEMPTS) {
            lockoutUntil = Instant.now();
            logger.warn("配对尝试超过限制，锁定 {} 秒", PAIR_LOCKOUT_SECS);
            return PairingResult.locked(PAIR_LOCKOUT_SECS);
        }

        logger.warn("配对失败，尝试次数: {}", failedAttemptCount);
        return PairingResult.failure();
    }

    /**
     * 检查 token 是否有效
     *
     * @param token bearer token
     * @return 是否有效
     */
    public boolean isAuthenticated(String token) {
        if (!requirePairing) {
            return true;
        }
        String hashed = hashToken(token);
        return pairedTokens.contains(hashed);
    }

    /**
     * 是否已配对
     *
     * @return 是否已配对
     */
    public boolean isPaired() {
        return !pairedTokens.isEmpty();
    }

    /**
     * 获取所有已配对的 token 哈希
     *
     * @return token 哈希数组
     */
    public String[] getTokens() {
        return pairedTokens.toArray(new String[0]);
    }

    /**
     * 加载已存在的 token 到配对守卫
     * 用于应用重启后恢复已配对的 token
     *
     * @param existingTokens 已存在的 token 哈希数组
     */
    public void loadExistingTokens(String[] existingTokens) {
        if (existingTokens == null || existingTokens.length == 0) {
            return;
        }

        int addedCount = 0;
        for (String token : existingTokens) {
            if (token != null && !token.isEmpty()) {
                if (isTokenHash(token)) {
                    pairedTokens.add(token);
                    addedCount++;
                } else {
                    pairedTokens.add(hashToken(token));
                    addedCount++;
                }
            }
        }

        if (addedCount > 0) {
            logger.info("已加载 {} 个已存在的 token", addedCount);
        }
    }

    /**
     * 生成 6 位数字配对码
     * 使用 SecureRandom 确保密码学安全性
     *
     * @return 配对码
     */
    private String generateCode() {
        int code = SECURE_RANDOM.nextInt(900000) + 100000;
        return String.format("%06d", code);
    }

    /**
     * 生成 bearer token
     *
     * @return bearer token
     */
    private String generateToken() {
        // 生成 UUID 作为 token
        return "wo_" + java.util.UUID.randomUUID().toString().replace("-", "");
    }

    /**
     * 对 token 进行 SHA-256 哈希
     *
     * @param token token
     * @return 哈希值（小写十六进制）
     */
    public static String hashToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes());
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
            throw new RuntimeException("SHA-256 算法不可用", e);
        }
    }

    /**
     * 检查是否为 token 哈希
     *
     * @param value 值
     * @return 是否为哈希
     */
    private boolean isTokenHash(String value) {
        return value.length() == 64 && value.matches("[0-9a-f]+");
    }

    /**
     * 常量时间字符串比较，防止时序攻击
     *
     * @param a 字符串 a
     * @param b 字符串 b
     * @return 是否相等
     */
    private boolean constantTimeEq(String a, String b) {
        byte[] aBytes = a.getBytes();
        byte[] bBytes = b.getBytes();

        // 长度不同直接返回 false
        if (aBytes.length != bBytes.length) {
            return false;
        }

        int result = 0;
        for (int i = 0; i < aBytes.length; i++) {
            result |= aBytes[i] ^ bBytes[i];
        }
        return result == 0;
    }

    /**
     * 配对结果
     */
    public static class PairingResult {
        private final boolean success;
        private final String token;
        private final boolean locked;
        private final long lockoutSeconds;

        private PairingResult(boolean success, String token, boolean locked, long lockoutSeconds) {
            this.success = success;
            this.token = token;
            this.locked = locked;
            this.lockoutSeconds = lockoutSeconds;
        }

        public static PairingResult success(String token) {
            return new PairingResult(true, token, false, 0);
        }

        public static PairingResult failure() {
            return new PairingResult(false, null, false, 0);
        }

        public static PairingResult locked(long lockoutSeconds) {
            return new PairingResult(false, null, true, lockoutSeconds);
        }

        public boolean isSuccess() {
            return success;
        }

        public String getToken() {
            return token;
        }

        public boolean isLocked() {
            return locked;
        }

        public long getLockoutSeconds() {
            return lockoutSeconds;
        }
    }
}
