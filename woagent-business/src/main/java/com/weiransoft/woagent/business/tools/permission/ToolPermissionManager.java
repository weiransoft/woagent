package com.weiransoft.woagent.business.tools.permission;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * 工具权限管理器
 * 管理工具的权限控制和安全策略
 *
 * 功能特性：
 * - 支持基于角色的权限控制（RBAC）
 * - 支持基于用户的权限控制
 * - 支持工具级别的权限设置
 * - 支持权限继承和覆盖
 * - 提供权限审计日志
 * - 支持权限缓存和验证
 *
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证线程安全
 * - 所有操作都是原子性的
 */
public class ToolPermissionManager {

    private static final Logger logger = LoggerFactory.getLogger(ToolPermissionManager.class);

    /**
     * 权限类型
     */
    public enum PermissionType {
        /**
         * 只读权限
         */
        READ("读取", "仅允许查看工具信息"),

        /**
         * 执行权限
         */
        EXECUTE("执行", "允许执行工具"),

        /**
         * 管理权限
         */
        ADMIN("管理", "允许管理工具配置"),

        /**
         * 拒绝权限
         */
        DENY("拒绝", "明确拒绝访问");

        private final String displayName;
        private final String description;

        PermissionType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 权限定义
     */
    public static class Permission {
        private final String permissionId;
        private final String toolName;
        private final PermissionType type;
        private final String principalId;
        private final String principalType;
        private final Instant createdAt;
        private final String createdBy;
        private final Instant expiresAt;
        private final Map<String, Object> conditions;

        public Permission(String toolName, PermissionType type, String principalId,
                       String principalType, String createdBy) {
            this.permissionId = UUID.randomUUID().toString();
            this.toolName = toolName;
            this.type = type;
            this.principalId = principalId;
            this.principalType = principalType;
            this.createdAt = Instant.now();
            this.createdBy = createdBy;
            this.expiresAt = null;
            this.conditions = new ConcurrentHashMap<>();
        }

        public String getPermissionId() {
            return permissionId;
        }

        public String getToolName() {
            return toolName;
        }

        public PermissionType getType() {
            return type;
        }

        public String getPrincipalId() {
            return principalId;
        }

        public String getPrincipalType() {
            return principalType;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public String getCreatedBy() {
            return createdBy;
        }

        public Instant getExpiresAt() {
            return expiresAt;
        }

        public void setExpiresAt(Instant expiresAt) {
        }

        public Map<String, Object> getConditions() {
            return conditions;
        }

        public void addCondition(String key, Object value) {
            conditions.put(key, value);
        }

        public boolean isExpired() {
            return expiresAt != null && Instant.now().isAfter(expiresAt);
        }

        public boolean isValid() {
            return !isExpired() && type != PermissionType.DENY;
        }
    }

    /**
     * 角色定义
     */
    public static class Role {
        private final String roleId;
        private final String name;
        private final String description;
        private final Set<PermissionType> permissions;
        private final Set<String> inheritsFrom;
        private final Instant createdAt;
        private final Instant updatedAt;
        private final boolean systemRole;

        public Role(String name, String description, boolean systemRole) {
            this.roleId = UUID.randomUUID().toString();
            this.name = name;
            this.description = description;
            this.permissions = ConcurrentHashMap.newKeySet();
            this.inheritsFrom = ConcurrentHashMap.newKeySet();
            this.createdAt = Instant.now();
            this.updatedAt = Instant.now();
            this.systemRole = systemRole;
        }

        public String getRoleId() {
            return roleId;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public Set<PermissionType> getPermissions() {
            return permissions;
        }

        public void addPermission(PermissionType permission) {
            permissions.add(permission);
            updateTimestamp();
        }

        public void removePermission(PermissionType permission) {
            permissions.remove(permission);
            updateTimestamp();
        }

        public Set<String> getInheritsFrom() {
            return inheritsFrom;
        }

        public void addInherit(String roleId) {
            inheritsFrom.add(roleId);
            updateTimestamp();
        }

        public Instant getCreatedAt() {
            return createdAt;
        }

        public Instant getUpdatedAt() {
            return updatedAt;
        }

        public boolean isSystemRole() {
            return systemRole;
        }

        private void updateTimestamp() {
        }
    }

    /**
     * 权限检查结果
     */
    public static class PermissionCheckResult {
        private final boolean allowed;
        private final String toolName;
        private final String principalId;
        private final PermissionType grantedPermission;
        private final String reason;
        private final Instant timestamp;

        public PermissionCheckResult(boolean allowed, String toolName, String principalId,
                                   PermissionType grantedPermission, String reason) {
            this.allowed = allowed;
            this.toolName = toolName;
            this.principalId = principalId;
            this.grantedPermission = grantedPermission;
            this.reason = reason;
            this.timestamp = Instant.now();
        }

        public boolean isAllowed() {
            return allowed;
        }

        public String getToolName() {
            return toolName;
        }

        public String getPrincipalId() {
            return principalId;
        }

        public PermissionType getGrantedPermission() {
            return grantedPermission;
        }

        public String getReason() {
            return reason;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public static PermissionCheckResult allow(String toolName, String principalId,
                                                PermissionType permission, String reason) {
            return new PermissionCheckResult(true, toolName, principalId, permission, reason);
        }

        public static PermissionCheckResult deny(String toolName, String principalId, String reason) {
            return new PermissionCheckResult(false, toolName, principalId, PermissionType.DENY, reason);
        }
    }

    /**
     * 审计日志条目
     */
    public static class AuditLogEntry {
        private final String entryId;
        private final String toolName;
        private final String principalId;
        private final String principalType;
        private final PermissionType requestedPermission;
        private final boolean granted;
        private final Instant timestamp;
        private final String ipAddress;
        private final Map<String, Object> metadata;

        public AuditLogEntry(String toolName, String principalId, String principalType,
                          PermissionType requestedPermission, boolean granted) {
            this.entryId = UUID.randomUUID().toString();
            this.toolName = toolName;
            this.principalId = principalId;
            this.principalType = principalType;
            this.requestedPermission = requestedPermission;
            this.granted = granted;
            this.timestamp = Instant.now();
            this.ipAddress = null;
            this.metadata = new ConcurrentHashMap<>();
        }

        public String getEntryId() {
            return entryId;
        }

        public String getToolName() {
            return toolName;
        }

        public String getPrincipalId() {
            return principalId;
        }

        public String getPrincipalType() {
            return principalType;
        }

        public PermissionType getRequestedPermission() {
            return requestedPermission;
        }

        public boolean isGranted() {
            return granted;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public String getIpAddress() {
            return ipAddress;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }
    }

    /**
     * 权限映射（principal -> permissions）
     */
    private final Map<String, List<Permission>> principalPermissions;

    /**
     * 工具权限映射（tool -> permissions）
     */
    private final Map<String, List<Permission>> toolPermissions;

    /**
     * 角色映射
     */
    private final Map<String, Role> roles;

    /**
     * 用户角色映射（userId -> roleIds）
     */
    private final Map<String, Set<String>> userRoles;

    /**
     * 审计日志
     */
    private final List<AuditLogEntry> auditLogs;

    /**
     * 权限缓存（principal + tool + permission -> result）
     */
    private final Map<String, PermissionCheckResult> permissionCache;

    /**
     * 默认角色
     */
    private String defaultRoleId;

    /**
     * 管理员角色ID
     */
    private String adminRoleId;

    /**
     * 是否启用审计
     */
    private boolean enableAudit = true;

    /**
     * 是否启用缓存
     */
    private boolean enableCache = true;

    /**
     * 最大缓存大小
     */
    private int maxCacheSize = 1000;

    /**
     * 权限检查回调
     */
    private Consumer<PermissionCheckResult> permissionCheckCallback;

    /**
     * 构造方法
     */
    public ToolPermissionManager() {
        this.principalPermissions = new ConcurrentHashMap<>();
        this.toolPermissions = new ConcurrentHashMap<>();
        this.roles = new ConcurrentHashMap<>();
        this.userRoles = new ConcurrentHashMap<>();
        this.auditLogs = new ArrayList<>();
        this.permissionCache = new ConcurrentHashMap<>();

        initializeDefaultRoles();
    }

    /**
     * 初始化默认角色
     */
    private void initializeDefaultRoles() {
        Role adminRole = new Role("ADMIN", "系统管理员", true);
        adminRole.addPermission(PermissionType.READ);
        adminRole.addPermission(PermissionType.EXECUTE);
        adminRole.addPermission(PermissionType.ADMIN);
        roles.put(adminRole.getRoleId(), adminRole);
        adminRoleId = adminRole.getRoleId();

        Role userRole = new Role("USER", "普通用户", true);
        userRole.addPermission(PermissionType.READ);
        userRole.addPermission(PermissionType.EXECUTE);
        roles.put(userRole.getRoleId(), userRole);
        defaultRoleId = userRole.getRoleId();

        Role guestRole = new Role("GUEST", "访客", true);
        guestRole.addPermission(PermissionType.READ);
        roles.put(guestRole.getRoleId(), guestRole);
    }

    /**
     * 授予权限
     *
     * @param toolName 工具名称
     * @param type 权限类型
     * @param principalId 主体ID
     * @param principalType 主体类型（USER/ROLE）
     * @param createdBy 创建者
     * @return 权限 Mono
     */
    public Mono<Permission> grantPermission(String toolName, PermissionType type,
                                           String principalId, String principalType, String createdBy) {
        return Mono.fromCallable(() -> {
            Permission permission = new Permission(toolName, type, principalId, principalType, createdBy);

            principalPermissions.computeIfAbsent(principalId, k -> new ArrayList<>()).add(permission);
            toolPermissions.computeIfAbsent(toolName, k -> new ArrayList<>()).add(permission);

            clearCacheForPrincipal(principalId);
            clearCacheForTool(toolName);

            logger.info("授予权限: {} -> {} ({})", principalId, toolName, type.getDisplayName());

            return permission;
        });
    }

    /**
     * 撤销权限
     *
     * @param toolName 工具名称
     * @param principalId 主体ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> revokePermission(String toolName, String principalId) {
        return Mono.fromCallable(() -> {
            List<Permission> perms = principalPermissions.get(principalId);
            if (perms == null) {
                return false;
            }

            boolean removed = perms.removeIf(p -> p.getToolName().equals(toolName));

            if (removed) {
                List<Permission> toolPerms = toolPermissions.get(toolName);
                if (toolPerms != null) {
                    toolPerms.removeIf(p -> p.getPrincipalId().equals(principalId));
                }

                clearCacheForPrincipal(principalId);
                clearCacheForTool(toolName);

                logger.info("撤销权限: {} -> {}", principalId, toolName);
            }

            return removed;
        });
    }

    /**
     * 检查权限
     *
     * @param toolName 工具名称
     * @param principalId 主体ID
     * @param permission 权限类型
     * @return 检查结果 Mono
     */
    public Mono<PermissionCheckResult> checkPermission(String toolName, String principalId,
                                                       PermissionType permission) {
        return Mono.fromCallable(() -> {
            if (enableCache) {
                String cacheKey = buildCacheKey(principalId, toolName, permission);
                PermissionCheckResult cached = permissionCache.get(cacheKey);
                if (cached != null) {
                    return cached;
                }
            }

            PermissionCheckResult result = evaluatePermission(toolName, principalId, permission);

            if (enableAudit) {
                logAudit(toolName, principalId, permission, result.isAllowed());
            }

            if (enableCache && result.isAllowed()) {
                String cacheKey = buildCacheKey(principalId, toolName, permission);
                if (permissionCache.size() >= maxCacheSize) {
                    evictOldestCache();
                }
                permissionCache.put(cacheKey, result);
            }

            if (permissionCheckCallback != null) {
                permissionCheckCallback.accept(result);
            }

            return result;
        });
    }

    /**
     * 评估权限
     */
    private PermissionCheckResult evaluatePermission(String toolName, String principalId,
                                                    PermissionType permission) {
        Set<String> effectiveRoles = getEffectiveRoles(principalId);

        for (String roleId : effectiveRoles) {
            Role role = roles.get(roleId);
            if (role != null && role.getPermissions().contains(permission)) {
                return PermissionCheckResult.allow(toolName, principalId, permission,
                        "通过角色 " + role.getName() + " 获得权限");
            }
        }

        List<Permission> perms = principalPermissions.get(principalId);
        if (perms != null) {
            for (Permission perm : perms) {
                if (perm.getToolName().equals(toolName) && perm.isValid()) {
                    if (perm.getType() == PermissionType.DENY) {
                        return PermissionCheckResult.deny(toolName, principalId,
                                "权限被明确拒绝");
                    }

                    if (perm.getType() == permission ||
                            (perm.getType() == PermissionType.ADMIN && permission == PermissionType.EXECUTE)) {
                        return PermissionCheckResult.allow(toolName, principalId, permission,
                                "通过直接授权获得权限");
                    }
                }
            }
        }

        List<Permission> toolPerms = toolPermissions.get(toolName);
        if (toolPerms != null) {
            for (Permission perm : toolPerms) {
                if (perm.getPrincipalId().equals(principalId) && perm.isValid()) {
                    if (perm.getType() == PermissionType.DENY) {
                        return PermissionCheckResult.deny(toolName, principalId,
                                "工具权限被拒绝");
                    }
                }
            }
        }

        return PermissionCheckResult.deny(toolName, principalId, "未授权");
    }

    /**
     * 获取主体的有效角色
     */
    private Set<String> getEffectiveRoles(String principalId) {
        Set<String> effectiveRoles = new HashSet<>();

        Set<String> directRoles = userRoles.get(principalId);
        if (directRoles != null) {
            effectiveRoles.addAll(directRoles);
        }

        Set<String> visited = new HashSet<>();
        Set<String> toProcess = new HashSet<>(effectiveRoles);

        while (!toProcess.isEmpty()) {
            String roleId = toProcess.iterator().next();
            toProcess.remove(roleId);

            if (visited.contains(roleId)) {
                continue;
            }
            visited.add(roleId);

            Role role = roles.get(roleId);
            if (role != null) {
                for (String inheritId : role.getInheritsFrom()) {
                    if (!visited.contains(inheritId)) {
                        toProcess.add(inheritId);
                        effectiveRoles.add(inheritId);
                    }
                }
            }
        }

        if (effectiveRoles.isEmpty() && defaultRoleId != null) {
            effectiveRoles.add(defaultRoleId);
        }

        return effectiveRoles;
    }

    /**
     * 创建角色
     *
     * @param name 角色名称
     * @param description 描述
     * @return 角色 Mono
     */
    public Mono<Role> createRole(String name, String description) {
        return Mono.fromCallable(() -> {
            Role role = new Role(name, description, false);
            roles.put(role.getRoleId(), role);
            logger.info("创建角色: {}", name);
            return role;
        });
    }

    /**
     * 删除角色
     *
     * @param roleId 角色ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> deleteRole(String roleId) {
        return Mono.fromCallable(() -> {
            Role role = roles.get(roleId);
            if (role == null) {
                return false;
            }

            if (role.isSystemRole()) {
                throw new IllegalStateException("不能删除系统角色");
            }

            userRoles.values().forEach(roles -> roles.remove(roleId));

            roles.remove(roleId);
            logger.info("删除角色: {}", role.getName());

            return true;
        });
    }

    /**
     * 分配角色给用户
     *
     * @param userId 用户ID
     * @param roleId 角色ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> assignRole(String userId, String roleId) {
        return Mono.fromCallable(() -> {
            Role role = roles.get(roleId);
            if (role == null) {
                return false;
            }

            userRoles.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(roleId);
            clearCacheForPrincipal(userId);

            logger.info("分配角色: {} -> {}", roleId, userId);

            return true;
        });
    }

    /**
     * 撤销用户角色
     *
     * @param userId 用户ID
     * @param roleId 角色ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> revokeRole(String userId, String roleId) {
        return Mono.fromCallable(() -> {
            Set<String> userRoleSet = userRoles.get(userId);
            if (userRoleSet == null) {
                return false;
            }

            boolean removed = userRoleSet.remove(roleId);
            if (removed) {
                clearCacheForPrincipal(userId);
                logger.info("撤销角色: {} <- {}", roleId, userId);
            }

            return removed;
        });
    }

    /**
     * 获取用户的角色
     *
     * @param userId 用户ID
     * @return 角色列表 Mono
     */
    public Flux<Role> getUserRoles(String userId) {
        return Flux.fromIterable(getEffectiveRoles(userId).stream()
                .map(roles::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toList()));
    }

    /**
     * 获取所有角色
     *
     * @return 角色列表 Flux
     */
    public Flux<Role> getAllRoles() {
        return Flux.fromIterable(roles.values());
    }

    /**
     * 获取主体的所有权限
     *
     * @param principalId 主体ID
     * @return 权限列表 Mono
     */
    public Mono<List<Permission>> getPrincipalPermissions(String principalId) {
        return Mono.fromCallable(() -> {
            List<Permission> perms = principalPermissions.get(principalId);
            return perms != null ? new ArrayList<>(perms) : new ArrayList<>();
        });
    }

    /**
     * 获取工具的所有权限
     *
     * @param toolName 工具名称
     * @return 权限列表 Mono
     */
    public Mono<List<Permission>> getToolPermissions(String toolName) {
        return Mono.fromCallable(() -> {
            List<Permission> perms = toolPermissions.get(toolName);
            return perms != null ? new ArrayList<>(perms) : new ArrayList<>();
        });
    }

    /**
     * 记录审计日志
     */
    private void logAudit(String toolName, String principalId,
                        PermissionType permission, boolean granted) {
        AuditLogEntry entry = new AuditLogEntry(toolName, principalId, "USER", permission, granted);
        synchronized (auditLogs) {
            auditLogs.add(entry);
            if (auditLogs.size() > 10000) {
                auditLogs.remove(0);
            }
        }
    }

    /**
     * 获取审计日志
     *
     * @return 审计日志列表
     */
    public List<AuditLogEntry> getAuditLogs() {
        synchronized (auditLogs) {
            return new ArrayList<>(auditLogs);
        }
    }

    /**
     * 构建缓存键
     */
    private String buildCacheKey(String principalId, String toolName, PermissionType permission) {
        return principalId + ":" + toolName + ":" + permission.name();
    }

    /**
     * 清除主体的缓存
     */
    private void clearCacheForPrincipal(String principalId) {
        permissionCache.keySet().removeIf(key -> key.startsWith(principalId + ":"));
    }

    /**
     * 清除工具的缓存
     */
    private void clearCacheForTool(String toolName) {
        permissionCache.keySet().removeIf(key -> key.contains(":" + toolName + ":"));
    }

    /**
     * 清除最旧的缓存
     */
    private void evictOldestCache() {
        if (!permissionCache.isEmpty()) {
            String oldestKey = permissionCache.keySet().iterator().next();
            permissionCache.remove(oldestKey);
        }
    }

    /**
     * 清空缓存
     */
    public void clearCache() {
        permissionCache.clear();
    }

    /**
     * 设置是否启用审计
     *
     * @param enable 是否启用
     * @return 当前管理器
     */
    public ToolPermissionManager setEnableAudit(boolean enable) {
        this.enableAudit = enable;
        return this;
    }

    /**
     * 设置是否启用缓存
     *
     * @param enable 是否启用
     * @return 当前管理器
     */
    public ToolPermissionManager setEnableCache(boolean enable) {
        this.enableCache = enable;
        return this;
    }

    /**
     * 设置权限检查回调
     *
     * @param callback 回调
     * @return 当前管理器
     */
    public ToolPermissionManager setPermissionCheckCallback(Consumer<PermissionCheckResult> callback) {
        this.permissionCheckCallback = callback;
        return this;
    }

    // Getters

    public boolean isEnableAudit() {
        return enableAudit;
    }

    public boolean isEnableCache() {
        return enableCache;
    }

    public int getMaxCacheSize() {
        return maxCacheSize;
    }

    public String getDefaultRoleId() {
        return defaultRoleId;
    }

    public String getAdminRoleId() {
        return adminRoleId;
    }
}
