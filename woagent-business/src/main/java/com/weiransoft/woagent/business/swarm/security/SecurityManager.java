package com.weiransoft.woagent.business.swarm.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 安全管理器
 * 提供消息加密和权限控制功能
 * 
 * 根据智能代理集群模块 PRD，SecurityManager 负责：
 * - 消息加密/解密
 * - 权限验证
 * - 访问控制
 * - 安全审计
 */
@Component("swarmSecurityManager")
@Qualifier("swarmSecurityManager")
public class SecurityManager {

    private static final Logger logger = LoggerFactory.getLogger(SecurityManager.class);

    /**
     * 加密算法
     */
    private static final String ENCRYPTION_ALGORITHM = "AES/GCM/NoPadding";

    /**
     * 密钥长度
     */
    private static final int KEY_LENGTH = 256;

    /**
     * GCM 标签长度
     */
    private static final int GCM_TAG_LENGTH = 128;

    /**
     * IV 长度
     */
    private static final int IV_LENGTH = 12;

    /**
     * 主密钥
     */
    private SecretKey masterKey;

    /**
     * 角色权限映射
     */
    private final Map<String, Set<String>> rolePermissions;

    /**
     * 用户角色映射
     */
    private final Map<String, Set<String>> userRoles;

    /**
     * 审计日志
     */
    private final List<AuditLog> auditLogs;

    /**
     * 访问令牌
     */
    private final Map<String, AccessToken> accessTokens;

    /**
     * 构造方法
     */
    public SecurityManager() {
        this.rolePermissions = new ConcurrentHashMap<>();
        this.userRoles = new ConcurrentHashMap<>();
        this.auditLogs = new ArrayList<>();
        this.accessTokens = new ConcurrentHashMap<>();

        // 初始化主密钥
        initializeMasterKey();

        // 初始化默认角色和权限
        initializeDefaultRolesAndPermissions();
    }

    /**
     * 初始化主密钥
     */
    private void initializeMasterKey() {
        try {
            KeyGenerator keyGen = KeyGenerator.getInstance("AES");
            keyGen.init(KEY_LENGTH, new SecureRandom());
            this.masterKey = keyGen.generateKey();
            logger.info("主密钥初始化完成");
        } catch (NoSuchAlgorithmException e) {
            logger.error("初始化主密钥失败", e);
            throw new RuntimeException("无法初始化主密钥", e);
        }
    }

    /**
     * 初始化默认角色和权限
     */
    private void initializeDefaultRolesAndPermissions() {
        // 管理员角色
        Set<String> adminPerms = new HashSet<>();
        adminPerms.add("swarm:create");
        adminPerms.add("swarm:delete");
        adminPerms.add("swarm:manage");
        adminPerms.add("agent:spawn");
        adminPerms.add("agent:kill");
        adminPerms.add("task:assign");
        adminPerms.add("task:cancel");
        adminPerms.add("workflow:create");
        adminPerms.add("workflow:manage");
        adminPerms.add("consensus:vote");
        adminPerms.add("consensus:approve");
        rolePermissions.put("admin", adminPerms);

        // 管理者角色
        Set<String> managerPerms = new HashSet<>();
        managerPerms.add("swarm:view");
        managerPerms.add("agent:spawn");
        managerPerms.add("task:assign");
        managerPerms.add("workflow:view");
        managerPerms.add("consensus:vote");
        rolePermissions.put("manager", managerPerms);

        // 工作者角色
        Set<String> workerPerms = new HashSet<>();
        workerPerms.add("task:execute");
        workerPerms.add("task:report");
        workerPerms.add("consensus:vote");
        rolePermissions.put("worker", workerPerms);

        // 观察者角色
        Set<String> observerPerms = new HashSet<>();
        observerPerms.add("swarm:view");
        observerPerms.add("task:view");
        observerPerms.add("workflow:view");
        rolePermissions.put("observer", observerPerms);
    }

    // ==================== 加密/解密 ====================

    /**
     * 加密消息
     * 
     * @param plaintext 明文
     * @return 加密结果 Mono
     */
    public Mono<EncryptedData> encrypt(String plaintext) {
        return Mono.fromCallable(() -> {
            if (plaintext == null) {
                throw new IllegalArgumentException("明文不能为空");
            }

            try {
                // 生成 IV
                byte[] iv = new byte[IV_LENGTH];
                SecureRandom random = new SecureRandom();
                random.nextBytes(iv);

                // 加密
                Cipher cipher = Cipher.getInstance(ENCRYPTION_ALGORITHM);
                GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, iv);
                cipher.init(Cipher.ENCRYPT_MODE, masterKey, spec);

                byte[] ciphertext = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));

                return new EncryptedData(iv, ciphertext, Instant.now());
            } catch (Exception e) {
                logger.error("加密失败", e);
                throw new RuntimeException("加密失败", e);
            }
        });
    }

    /**
     * 解密消息
     * 
     * @param encryptedData 加密数据
     * @return 明文 Mono
     */
    public Mono<String> decrypt(EncryptedData encryptedData) {
        return Mono.fromCallable(() -> {
            if (encryptedData == null) {
                throw new IllegalArgumentException("加密数据不能为空");
            }

            try {
                Cipher cipher = Cipher.getInstance(ENCRYPTION_ALGORITHM);
                GCMParameterSpec spec = new GCMParameterSpec(GCM_TAG_LENGTH, encryptedData.getIv());
                cipher.init(Cipher.DECRYPT_MODE, masterKey, spec);

                byte[] plaintext = cipher.doFinal(encryptedData.getCiphertext());
                return new String(plaintext, StandardCharsets.UTF_8);
            } catch (Exception e) {
                logger.error("解密失败", e);
                throw new RuntimeException("解密失败", e);
            }
        });
    }

    // ==================== 权限管理 ====================

    /**
     * 检查权限
     * 
     * @param userId 用户 ID
     * @param permission 权限
     * @return 是否有权限 Mono
     */
    public Mono<Boolean> checkPermission(String userId, String permission) {
        return Mono.fromCallable(() -> {
            Set<String> roles = userRoles.get(userId);
            if (roles == null || roles.isEmpty()) {
                auditAccess(userId, permission, false, "用户无角色");
                return false;
            }

            for (String role : roles) {
                Set<String> perms = rolePermissions.get(role);
                if (perms != null && perms.contains(permission)) {
                    auditAccess(userId, permission, true, null);
                    return true;
                }
            }

            auditAccess(userId, permission, false, "权限不足");
            return false;
        });
    }

    /**
     * 授予角色
     * 
     * @param userId 用户 ID
     * @param role 角色
     * @return 是否成功 Mono
     */
    public Mono<Boolean> grantRole(String userId, String role) {
        return Mono.fromCallable(() -> {
            if (!rolePermissions.containsKey(role)) {
                logger.warn("未知角色: {}", role);
                return false;
            }

            userRoles.computeIfAbsent(userId, k -> new HashSet<>()).add(role);
            logger.info("授予用户角色: {} -> {}", userId, role);
            return true;
        });
    }

    /**
     * 撤销角色
     * 
     * @param userId 用户 ID
     * @param role 角色
     * @return 是否成功 Mono
     */
    public Mono<Boolean> revokeRole(String userId, String role) {
        return Mono.fromCallable(() -> {
            Set<String> roles = userRoles.get(userId);
            if (roles == null) {
                return false;
            }

            boolean removed = roles.remove(role);
            if (removed) {
                logger.info("撤销用户角色: {} <- {}", userId, role);
            }
            return removed;
        });
    }

    /**
     * 获取用户角色
     * 
     * @param userId 用户 ID
     * @return 角色列表 Mono
     */
    public Mono<Set<String>> getUserRoles(String userId) {
        return Mono.justOrEmpty(userRoles.get(userId))
                .defaultIfEmpty(Collections.emptySet());
    }

    /**
     * 获取用户权限
     * 
     * @param userId 用户 ID
     * @return 权限列表 Mono
     */
    public Mono<Set<String>> getUserPermissions(String userId) {
        return Mono.fromCallable(() -> {
            Set<String> roles = userRoles.get(userId);
            if (roles == null) {
                return Collections.<String>emptySet();
            }

            Set<String> allPermissions = new HashSet<>();
            for (String role : roles) {
                Set<String> perms = rolePermissions.get(role);
                if (perms != null) {
                    allPermissions.addAll(perms);
                }
            }
            return allPermissions;
        });
    }

    // ==================== 访问令牌 ====================

    /**
     * 创建访问令牌
     * 
     * @param userId 用户 ID
     * @param expiresInSeconds 过期时间（秒）
     * @return 访问令牌 Mono
     */
    public Mono<AccessToken> createAccessToken(String userId, long expiresInSeconds) {
        return Mono.fromCallable(() -> {
            String tokenId = UUID.randomUUID().toString();
            String tokenValue = generateTokenValue();

            AccessToken token = new AccessToken(
                    tokenId,
                    tokenValue,
                    userId,
                    Instant.now().plusSeconds(expiresInSeconds)
            );

            accessTokens.put(tokenValue, token);
            logger.info("创建访问令牌: {} (用户: {})", tokenId, userId);

            return token;
        });
    }

    /**
     * 验证访问令牌
     * 
     * @param tokenValue 令牌值
     * @return 令牌信息 Mono
     */
    public Mono<AccessToken> validateToken(String tokenValue) {
        return Mono.fromCallable(() -> {
            AccessToken token = accessTokens.get(tokenValue);
            if (token == null) {
                throw new SecurityException("无效的访问令牌");
            }

            if (token.isExpired()) {
                accessTokens.remove(tokenValue);
                throw new SecurityException("访问令牌已过期");
            }

            return token;
        });
    }

    /**
     * 撤销访问令牌
     * 
     * @param tokenValue 令牌值
     * @return 是否成功 Mono
     */
    public Mono<Boolean> revokeToken(String tokenValue) {
        return Mono.fromCallable(() -> {
            AccessToken removed = accessTokens.remove(tokenValue);
            if (removed != null) {
                logger.info("撤销访问令牌: {}", removed.getTokenId());
                return true;
            }
            return false;
        });
    }

    /**
     * 生成令牌值
     */
    private String generateTokenValue() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    // ==================== 审计日志 ====================

    /**
     * 记录访问审计
     */
    private void auditAccess(String userId, String permission, boolean granted, String reason) {
        AuditLog log = new AuditLog();
        log.setLogId(UUID.randomUUID().toString());
        log.setUserId(userId);
        log.setAction("permission_check");
        log.setResource(permission);
        log.setGranted(granted);
        log.setReason(reason);
        log.setTimestamp(Instant.now());

        auditLogs.add(log);

        // 限制日志大小
        if (auditLogs.size() > 10000) {
            auditLogs.remove(0);
        }
    }

    /**
     * 记录安全事件
     * 
     * @param userId 用户 ID
     * @param action 动作
     * @param resource 资源
     * @param success 是否成功
     * @param details 详情
     */
    public void auditEvent(String userId, String action, String resource, 
                           boolean success, String details) {
        AuditLog log = new AuditLog();
        log.setLogId(UUID.randomUUID().toString());
        log.setUserId(userId);
        log.setAction(action);
        log.setResource(resource);
        log.setGranted(success);
        log.setReason(details);
        log.setTimestamp(Instant.now());

        auditLogs.add(log);
        logger.info("安全审计: {} - {} - {} ({})", userId, action, resource, success ? "成功" : "失败");
    }

    /**
     * 获取审计日志
     * 
     * @param userId 用户 ID（可选）
     * @param limit 限制数量
     * @return 审计日志列表 Mono
     */
    public Mono<List<AuditLog>> getAuditLogs(String userId, int limit) {
        return Mono.fromCallable(() -> {
            List<AuditLog> result = new ArrayList<>();
            int count = 0;

            for (int i = auditLogs.size() - 1; i >= 0 && count < limit; i--) {
                AuditLog log = auditLogs.get(i);
                if (userId == null || userId.equals(log.getUserId())) {
                    result.add(log);
                    count++;
                }
            }

            return result;
        });
    }
}
