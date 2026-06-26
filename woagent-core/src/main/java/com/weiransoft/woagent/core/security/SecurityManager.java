package com.weiransoft.woagent.core.security;

import com.weiransoft.woagent.core.entity.AuditLogEntity;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import com.weiransoft.woagent.core.repository.AuditLogJpaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * 安全管理器
 * 提供认证、授权、权限管理、角色管理、审计日志等功能
 */
@Component
public class SecurityManager {

    /** 日志记录器 */
    private static final Logger logger = LoggerFactory.getLogger(SecurityManager.class);

    /** 审计日志仓储接口，用于持久化审计日志（延迟注入） */
    @Autowired(required = false)
    private AuditLogJpaRepository auditLogRepository;

    /** 用户权限存储 */
    private final Map<String, Set<String>> userPermissions = new ConcurrentHashMap<>();

    /** 角色定义存储 */
    private final Map<String, RoleDefinition> roles = new ConcurrentHashMap<>();

    /** 用户角色存储 */
    private final Map<String, Set<String>> userRoles = new ConcurrentHashMap<>();

    /** 审计日志内存缓存，用于快速查询最近日志 */
    private final List<AuditLogEntry> auditLogs = new CopyOnWriteArrayList<>();

    /** 审计日志内存缓存最大条数 */
    private static final int MAX_AUDIT_LOG_SIZE = 1000;

    /** 审计日志保留天数，默认 180 天 */
    private static final int AUDIT_LOG_RETENTION_DAYS = 180;

    /**
     * Token 默认有效期（24 小时，单位毫秒）
     */
    private static final long DEFAULT_TOKEN_TTL_MS = 24L * 60L * 60L * 1000L;

    /**
     * HMAC-SHA256 算法名称
     */
    private static final String HMAC_SHA256 = "HmacSHA256";

    /**
     * Token 版本号，写入 token 负载中，便于未来算法升级时识别旧 token
     */
    private static final String TOKEN_VERSION = "v1";

    /**
     * HMAC 签名密钥（线程安全，启动时初始化）
     * <p>生产环境应从配置中心/KMS 注入，此处为单元测试提供独立配置入口</p>
     */
    private final SecretKeySpec signingKey;

    /**
     * 安全随机数生成器（用于生成 nonce）
     */
    private final SecureRandom secureRandom = new SecureRandom();

    private static final DateTimeFormatter LOG_DATE_FORMAT =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").withZone(ZoneId.systemDefault());

    /**
     * 构造函数，初始化默认角色与签名密钥
     * <p>优先从环境变量 WOAGENT_TOKEN_SECRET 读取 HMAC 密钥，未设置时回退到 JVM 启动随机数</p>
     */
    public SecurityManager() {
        this(resolveSigningKey());
    }

    /**
     * 注入签名的构造函数（便于测试与外部密钥管理）
     *
     * @param keyMaterial 密钥原始字节
     */
    public SecurityManager(byte[] keyMaterial) {
        if (keyMaterial == null || keyMaterial.length < 32) {
            throw new IllegalArgumentException("HMAC 密钥长度必须 >= 32 字节（256 位）");
        }
        this.signingKey = new SecretKeySpec(keyMaterial, HMAC_SHA256);
        initDefaultRoles();
    }

    /**
     * 解析签名密钥
     * 1. 优先从环境变量 WOAGENT_TOKEN_SECRET 读取
     * 2. 未设置时回退到 JVM 启动随机数（仅适合单进程演示，禁止用于生产）
     */
    private static byte[] resolveSigningKey() {
        String envKey = System.getenv("WOAGENT_TOKEN_SECRET");
        if (envKey != null && envKey.length() >= 32) {
            return envKey.getBytes(StandardCharsets.UTF_8);
        }
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        return random;
    }

    /**
     * 初始化默认角色到存储中
     */
    private void initDefaultRoles() {
        roles.put("ADMIN", new RoleDefinition("ADMIN", "系统管理员，拥有所有权限", SYSTEM_PERMISSIONS));
        roles.put("DEVELOPER", new RoleDefinition("DEVELOPER", "开发者，可管理代码和工具",
            List.of("READ_TASK", "WRITE_TASK", "MANAGE_SKILL", "MANAGE_TOOLS")));
        roles.put("USER", new RoleDefinition("USER", "普通用户，可查看和执行任务",
            List.of("READ_TASK", "WRITE_TASK")));
        roles.put("GUEST", new RoleDefinition("GUEST", "访客，仅可查看",
            List.of("READ_TASK")));
    }

    /**
     * 生成 UUID
     * @return UUID
     */
    public String generateUUID() {
        return UUID.randomUUID().toString();
    }

    /**
     * 加密密码
     *
     * @param password 密码
     * @return 加密后的密码
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "加密密码",
            recordParameters = false,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<String> encryptPassword(String password) {
        return Mono.create(sink -> {
            try {
                MessageDigest md = MessageDigest.getInstance("SHA-256");
                byte[] hash = md.digest((password == null ? "" : password).getBytes());
                String encryptedPassword = Base64.getEncoder().encodeToString(hash);
                sink.success(encryptedPassword);
            } catch (NoSuchAlgorithmException e) {
                sink.error(e);
            }
        });
    }

    /**
     * 验证密码
     *
     * @param password 密码
     * @param encryptedPassword 加密后的密码
     * @return 是否匹配
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "验证密码",
            recordParameters = false,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<Boolean> verifyPassword(String password, String encryptedPassword) {
        if (password == null || encryptedPassword == null) {
            return Mono.just(false);
        }
        return encryptPassword(password)
                .map(encrypted -> encrypted.equals(encryptedPassword));
    }

    /**
     * 生成令牌
     * <p>使用 HMAC-SHA256 对用户ID+时间戳+过期时间+随机数进行签名，
     * 任何无法通过签名验证的 token 一律拒绝</p>
     * <p>token 格式：base64url(payloadJson).base64url(signature)</p>
     *
     * @param userId 用户ID
     * @return 令牌（带 HMAC 签名）
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "生成令牌: userId=#userId",
            recordParameters = true,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<String> generateToken(String userId) {
        return Mono.fromCallable(() -> {
            if (userId == null || userId.isEmpty()) {
                throw new IllegalArgumentException("userId 不能为空");
            }
            long now = System.currentTimeMillis();
            long expiry = now + DEFAULT_TOKEN_TTL_MS;
            // 16 字节随机数（128 位熵），base64url 后约 22 字符
            byte[] nonce = new byte[16];
            secureRandom.nextBytes(nonce);
            // 构造 payload：version|userIdLen|userId|issuedAt|expiry|nonce
            // 采用 userIdLen 长度前缀编码，避免 userId 中包含 | 时的转义/反解析问题
            byte[] userIdBytes = userId.getBytes(StandardCharsets.UTF_8);
            String payload = TOKEN_VERSION + "|" + userIdBytes.length + "|" + userId + "|"
                    + now + "|" + expiry + "|"
                    + Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
            String signature = hmacSign(payload);
            // 最终 token：base64url(payload).base64url(signature)
            String encodedPayload = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(payload.getBytes(StandardCharsets.UTF_8));
            return encodedPayload + "." + signature;
        });
    }

    /**
     * 验证令牌
     * <p>解析 token 后用相同 HMAC 密钥重新签名，恒定时间比对签名一致性，
     * 同时校验 token 版本和有效期</p>
     *
     * @param token 令牌
     * @return 是否有效
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "验证令牌",
            recordParameters = false,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<Boolean> verifyToken(String token) {
        return Mono.fromCallable(() -> {
            if (token == null || token.isEmpty()) {
                return false;
            }
            String[] parts = token.split("\\.");
            if (parts.length != 2) {
                return false;
            }
            String payload;
            String signature;
            try {
                payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
                signature = parts[1];
            } catch (IllegalArgumentException e) {
                return false;
            }
            // 1. 重新签名并恒定时间比对
            String expectedSignature = hmacSign(payload);
            if (!constantTimeEquals(expectedSignature, signature)) {
                return false;
            }
            // 2. 校验版本和过期时间
            // 负载格式：version|userIdLen|userId|issuedAt|expiry|nonce
            // 使用 userIdLen 长度前缀从 payload 中提取 userId，避免 userId 包含 | 时的歧义
            int firstSep = payload.indexOf('|');
            if (firstSep <= 0) {
                return false;
            }
            String version = payload.substring(0, firstSep);
            if (!TOKEN_VERSION.equals(version)) {
                return false;
            }
            int secondSep = payload.indexOf('|', firstSep + 1);
            if (secondSep <= 0) {
                return false;
            }
            int userIdLen;
            try {
                userIdLen = Integer.parseInt(payload.substring(firstSep + 1, secondSep));
            } catch (NumberFormatException e) {
                return false;
            }
            if (userIdLen < 0 || userIdLen > 1024) {
                return false;
            }
            int userIdStart = secondSep + 1;
            int userIdEnd = userIdStart + userIdLen;
            if (userIdEnd > payload.length() || payload.charAt(userIdEnd) != '|') {
                return false;
            }
            // 解析剩余字段：issuedAt|expiry|nonce
            String[] tail = payload.substring(userIdEnd + 1).split("\\|", -1);
            if (tail.length != 3) {
                return false;
            }
            long expiry;
            try {
                expiry = Long.parseLong(tail[1]);
            } catch (NumberFormatException e) {
                return false;
            }
            return System.currentTimeMillis() <= expiry;
        });
    }

    /**
     * 从令牌中获取用户ID
     * <p>仅当 token 通过 HMAC 签名校验且未过期时返回 userId，否则报错</p>
     *
     * @param token 令牌
     * @return 用户ID
     */
    public Mono<String> getUserIdFromToken(String token) {
        return verifyToken(token).flatMap(valid -> {
            if (!valid) {
                return Mono.error(new IllegalArgumentException("Invalid token"));
            }
            try {
                String[] parts = token.split("\\.");
                String payload = new String(Base64.getUrlDecoder().decode(parts[0]), StandardCharsets.UTF_8);
                int firstSep = payload.indexOf('|');
                int secondSep = payload.indexOf('|', firstSep + 1);
                int userIdLen = Integer.parseInt(payload.substring(firstSep + 1, secondSep));
                int userIdStart = secondSep + 1;
                return Mono.just(payload.substring(userIdStart, userIdStart + userIdLen));
            } catch (Exception e) {
                return Mono.error(e);
            }
        });
    }

    /**
     * 用 HMAC-SHA256 对输入字符串签名
     *
     * @param data 待签名数据
     * @return 签名（base64url 编码）
     */
    private String hmacSign(String data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(signingKey);
            byte[] raw = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
        } catch (Exception e) {
            throw new IllegalStateException("HMAC 签名失败", e);
        }
    }

    /**
     * 恒定时间字符串比较，规避时序攻击
     */
    private static boolean constantTimeEquals(String a, String b) {
        if (a == null || b == null) {
            return false;
        }
        byte[] ab = a.getBytes(StandardCharsets.UTF_8);
        byte[] bb = b.getBytes(StandardCharsets.UTF_8);
        if (ab.length != bb.length) {
            return false;
        }
        int diff = 0;
        for (int i = 0; i < ab.length; i++) {
            diff |= ab[i] ^ bb[i];
        }
        return diff == 0;
    }

    // ==================== 权限管理 ====================

    /**
     * 系统预定义权限列表
     */
    public static final List<String> SYSTEM_PERMISSIONS = List.of(
        "READ_TASK",
        "WRITE_TASK",
        "DELETE_TASK",
        "CREATE_SWARM",
        "MANAGE_SWARM",
        "MANAGE_SKILL",
        "MANAGE_WORKFLOW",
        "MANAGE_TOOLS",
        "MANAGE_CONFIG",
        "VIEW_AUDIT_LOG",
        "ADMIN"
    );

    /**
     * 列出系统所有可用权限
     *
     * @return 权限列表
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "列出系统权限",
            recordParameters = false,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<List<String>> listPermissions() {
        return Mono.just(new ArrayList<>(SYSTEM_PERMISSIONS));
    }

    /**
     * 获取用户的所有权限（含角色继承的权限）
     *
     * @param userId 用户 ID
     * @return 权限列表
     */
    public Mono<List<String>> getUserPermissions(String userId) {
        return Mono.fromCallable(() -> {
            if (userId == null || userId.trim().isEmpty()) {
                throw new IllegalArgumentException("用户 ID 不能为空");
            }
            Set<String> permissions = new java.util.HashSet<>();
            // 直接授予的权限
            Set<String> directPermissions = userPermissions.get(userId);
            if (directPermissions != null) {
                permissions.addAll(directPermissions);
            }
            // 通过角色继承的权限
            Set<String> userRoleSet = userRoles.get(userId);
            if (userRoleSet != null) {
                for (String roleName : userRoleSet) {
                    RoleDefinition role = roles.get(roleName);
                    if (role != null && role.permissions != null) {
                        permissions.addAll(role.permissions);
                    }
                }
            }
            return new ArrayList<>(permissions);
        });
    }

    /**
     * 检查用户是否拥有指定权限
     *
     * @param userId 用户 ID
     * @param permission 权限名称
     * @return 是否拥有权限
     */
    public Mono<Boolean> hasPermission(String userId, String permission) {
        return getUserPermissions(userId)
            .map(permissions -> permissions.contains(permission) || permissions.contains("ADMIN"));
    }

    /**
     * 授予用户权限
     *
     * @param userId 用户 ID
     * @param permission 权限名称
     * @return 操作结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "授予权限: userId=#userId, permission=#permission",
            recordParameters = true,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<Boolean> grantPermission(String userId, String permission) {
        return Mono.fromCallable(() -> {
            if (userId == null || userId.trim().isEmpty()) {
                throw new IllegalArgumentException("用户 ID 不能为空");
            }
            if (permission == null || permission.trim().isEmpty()) {
                throw new IllegalArgumentException("权限名称不能为空");
            }
            userPermissions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet())
                .add(permission.trim().toUpperCase());
            addAuditLog("GRANT_PERMISSION", userId, "授予权限: " + permission);
            return true;
        });
    }

    /**
     * 撤销用户权限
     *
     * @param userId 用户 ID
     * @param permission 权限名称
     * @return 操作结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "撤销权限: userId=#userId, permission=#permission",
            recordParameters = true,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<Boolean> revokePermission(String userId, String permission) {
        return Mono.fromCallable(() -> {
            if (userId == null || userId.trim().isEmpty()) {
                throw new IllegalArgumentException("用户 ID 不能为空");
            }
            if (permission == null || permission.trim().isEmpty()) {
                throw new IllegalArgumentException("权限名称不能为空");
            }
            Set<String> permissions = userPermissions.get(userId);
            if (permissions != null) {
                permissions.remove(permission.trim().toUpperCase());
            }
            addAuditLog("REVOKE_PERMISSION", userId, "撤销权限: " + permission);
            return true;
        });
    }

    // ==================== 角色管理 ====================

    /**
     * 列出所有角色
     *
     * @return 角色定义列表
     */
    public Mono<List<RoleDefinition>> listRoles() {
        return Mono.fromCallable(() -> new ArrayList<>(roles.values()));
    }



    /**
     * 创建角色
     *
     * @param roleName 角色名称
     * @param description 角色描述
     * @param permissions 角色拥有的权限列表
     * @return 操作结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "创建角色: roleName=#roleName",
            recordParameters = true,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<Boolean> createRole(String roleName, String description, List<String> permissions) {
        return Mono.fromCallable(() -> {
            if (roleName == null || roleName.trim().isEmpty()) {
                throw new IllegalArgumentException("角色名称不能为空");
            }
            roles.put(roleName.trim().toUpperCase(),
                new RoleDefinition(roleName.trim().toUpperCase(), description,
                    permissions != null ? new ArrayList<>(permissions) : List.of()));
            addAuditLog("CREATE_ROLE", "system", "创建角色: " + roleName);
            return true;
        });
    }

    /**
     * 删除角色
     *
     * @param roleName 角色名称
     * @return 操作结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "删除角色: roleName=#roleName",
            recordParameters = true,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<Boolean> deleteRole(String roleName) {
        return Mono.fromCallable(() -> {
            if (roleName == null || roleName.trim().isEmpty()) {
                throw new IllegalArgumentException("角色名称不能为空");
            }
            roles.remove(roleName.trim().toUpperCase());
            // 从所有用户中移除此角色
            userRoles.values().forEach(set -> set.remove(roleName.trim().toUpperCase()));
            addAuditLog("DELETE_ROLE", "system", "删除角色: " + roleName);
            return true;
        });
    }

    /**
     * 为用户分配角色
     *
     * @param userId 用户 ID
     * @param roleName 角色名称
     * @return 操作结果
     */
    @Observe(
            eventType = ObserverEvent.EventType.INFO,
            message = "分配角色: userId=#userId, roleName=#roleName",
            recordParameters = true,
            recordDuration = true,
            source = "security-manager"
    )
    public Mono<Boolean> assignRole(String userId, String roleName) {
        return Mono.fromCallable(() -> {
            if (userId == null || userId.trim().isEmpty()) {
                throw new IllegalArgumentException("用户 ID 不能为空");
            }
            if (roleName == null || roleName.trim().isEmpty()) {
                throw new IllegalArgumentException("角色名称不能为空");
            }
            userRoles.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet())
                .add(roleName.trim().toUpperCase());
            addAuditLog("ASSIGN_ROLE", userId, "分配角色: " + roleName);
            return true;
        });
    }

    /**
     * 撤销用户角色
     *
     * @param userId 用户 ID
     * @param roleName 角色名称
     * @return 操作结果
     */
    public Mono<Boolean> revokeRole(String userId, String roleName) {
        return Mono.fromCallable(() -> {
            if (userId == null || userId.trim().isEmpty()) {
                throw new IllegalArgumentException("用户 ID 不能为空");
            }
            if (roleName == null || roleName.trim().isEmpty()) {
                throw new IllegalArgumentException("角色名称不能为空");
            }
            Set<String> userRoleSet = userRoles.get(userId);
            if (userRoleSet != null) {
                userRoleSet.remove(roleName.trim().toUpperCase());
            }
            addAuditLog("REVOKE_ROLE", userId, "撤销角色: " + roleName);
            return true;
        });
    }

    /**
     * 获取用户的角色列表
     *
     * @param userId 用户 ID
     * @return 角色名称列表
     */
    public Mono<List<String>> getUserRoles(String userId) {
        return Mono.fromCallable(() -> {
            Set<String> userRoleSet = userRoles.get(userId);
            if (userRoleSet == null) {
                return List.of();
            }
            return new ArrayList<>(userRoleSet);
        });
    }

    // ==================== 审计日志 ====================

    /**
     * 获取审计日志
     *
     * @param limit 返回条数限制
     * @return 审计日志条目列表
     */
    public Mono<List<AuditLogEntry>> getAuditLogs(int limit) {
        return Mono.fromCallable(() -> {
            int size = auditLogs.size();
            int start = Math.max(0, size - Math.min(limit, size));
            if (start >= size) {
                return List.<AuditLogEntry>of();
            }
            List<AuditLogEntry> result = new ArrayList<>(auditLogs.subList(start, size));
            java.util.Collections.reverse(result);
            return result;
        });
    }

    /**
     * 添加审计日志条目
     * 同时将日志异步持久化到数据库，确保重启后不丢失
     *
     * @param action 操作类型
     * @param userId 用户 ID
     * @param detail 详情
     */
    private void addAuditLog(String action, String userId, String detail) {
        // 添加到内存缓存，用于快速查询最近日志
        if (auditLogs.size() >= MAX_AUDIT_LOG_SIZE) {
            auditLogs.remove(0);
        }
        auditLogs.add(new AuditLogEntry(
            Instant.now(),
            action,
            userId != null ? userId : "system",
            detail
        ));
        
        // 异步持久化到数据库
        persistAuditLogAsync(action, userId, detail);
    }
    
    /**
     * 异步持久化审计日志到数据库
     * 使用 @Async 注解确保不阻塞主流程
     *
     * @param action 操作类型
     * @param userId 用户 ID
     * @param detail 详情
     */
    @Async
    private void persistAuditLogAsync(String action, String userId, String detail) {
        if (auditLogRepository == null) {
            logger.debug("审计日志仓储未注入，跳过持久化");
            return;
        }
        
        try {
            // 创建审计日志实体
            AuditLogEntity entity = new AuditLogEntity();
            entity.setUserId(userId != null ? userId : "system");
            entity.setAction(action);
            entity.setResource("security-manager");
            entity.setGranted(true);
            entity.setReason(detail);
            entity.setTimestamp(Instant.now());
            entity.setEventType("SECURITY_EVENT");
            entity.setSourceSystem("SecurityManager");
            
            // 保存到数据库
            auditLogRepository.save(entity);
            logger.debug("审计日志已持久化：action={}, userId={}", action, userId);
        } catch (Exception e) {
            // 持久化失败不影响主流程，仅记录警告日志
            logger.warn("审计日志持久化失败：action={}, userId={}, error={}", 
                action, userId, e.getMessage());
        }
    }
    
    /**
     * 定期清理过期审计日志
     * 每天凌晨 2 点执行，清理超过保留天数的日志
     * 保留天数由 AUDIT_LOG_RETENTION_DAYS 常量定义（默认 180 天）
     */
    @Scheduled(cron = "0 0 2 * * ?")
    public void cleanupExpiredAuditLogs() {
        if (auditLogRepository == null) {
            logger.debug("审计日志仓储未注入，跳过清理任务");
            return;
        }
        
        try {
            // 计算过期时间点（当前时间 - 保留天数）
            Instant cutoffTime = Instant.now().minus(AUDIT_LOG_RETENTION_DAYS, ChronoUnit.DAYS);
            
            // 查询过期日志
            List<AuditLogEntity> expiredLogs = auditLogRepository.findByTimestampBetween(
                Instant.EPOCH, cutoffTime
            );
            
            if (expiredLogs.isEmpty()) {
                logger.info("没有过期的审计日志需要清理");
                return;
            }
            
            // 批量删除过期日志
            auditLogRepository.deleteAll(expiredLogs);
            logger.info("已清理 {} 条过期审计日志（保留天数：{}）", 
                expiredLogs.size(), AUDIT_LOG_RETENTION_DAYS);
        } catch (Exception e) {
            logger.error("清理过期审计日志失败：{}", e.getMessage(), e);
        }
    }

    // ==================== 内部数据类 ====================

    /**
     * 角色定义
     */
    public static class RoleDefinition {
        private final String name;
        private final String description;
        private final List<String> permissions;

        public RoleDefinition(String name, String description, List<String> permissions) {
            this.name = name;
            this.description = description;
            this.permissions = permissions != null
                ? List.copyOf(permissions) : List.of();
        }

        public String getName() { return name; }
        public String getDescription() { return description; }
        public List<String> getPermissions() { return permissions; }
    }

    /**
     * 审计日志条目
     */
    public static class AuditLogEntry {
        private final Instant timestamp;
        private final String action;
        private final String userId;
        private final String detail;

        public AuditLogEntry(Instant timestamp, String action, String userId, String detail) {
            this.timestamp = timestamp;
            this.action = action;
            this.userId = userId;
            this.detail = detail;
        }

        public Instant getTimestamp() { return timestamp; }
        public String getAction() { return action; }
        public String getUserId() { return userId; }
        public String getDetail() { return detail; }

        @Override
        public String toString() {
            return String.format("[%s] %s 用户%s %s",
                LOG_DATE_FORMAT.format(timestamp), action, userId, detail);
        }
    }
}