package com.weiransoft.woagent.core.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 默认权限管理器实现
 * 基于内存缓存和文件持久化的权限管理
 * 
 * 功能特性：
 * - 基于内存的权限缓存，性能优异
 * - 文件持久化存储，系统重启后保持数据
 * - 线程安全的权限操作
 * - 支持用户权限和角色权限
 * - 支持权限继承（角色权限自动授予用户）
 * 
 * 线程安全说明：
 * - 使用 ConcurrentHashMap 保证用户权限和角色权限的线程安全
 * - 所有权限操作都是原子性的
 * - 读取操作无锁，性能优异
 */
@Component
public class DefaultPermissionManager implements PermissionManager {

    private static final Logger logger = LoggerFactory.getLogger(DefaultPermissionManager.class);

    /**
     * 权限存储
     */
    private final PermissionStorage permissionStorage;

    /**
     * 用户权限映射（内存缓存）
     * 键为用户 ID，值为用户权限集合
     */
    private final Map<String, Set<String>> userPermissions = new ConcurrentHashMap<>();

    /**
     * 用户角色映射（内存缓存）
     * 键为用户 ID，值为用户角色集合
     */
    private final Map<String, Set<String>> userRoles = new ConcurrentHashMap<>();

    /**
     * 角色权限映射（内存缓存）
     * 键为角色 ID，值为角色权限集合
     */
    private final Map<String, Set<String>> rolePermissions = new ConcurrentHashMap<>();

    /**
     * 构造方法
     */
    public DefaultPermissionManager() {
        this.permissionStorage = new FilePermissionStorage();
        loadPermissionsFromStorage();
        logger.info("默认权限管理器初始化完成");
    }

    /**
     * 构造方法（用于测试）
     * 
     * @param permissionStorage 权限存储
     */
    public DefaultPermissionManager(PermissionStorage permissionStorage) {
        this.permissionStorage = permissionStorage;
        loadPermissionsFromStorage();
        logger.info("默认权限管理器初始化完成");
    }

    /**
     * 从存储加载权限数据
     */
    private void loadPermissionsFromStorage() {
        // 加载用户权限
        for (String userId : getStoredUserIds()) {
            Set<String> permissions = permissionStorage.loadUserPermissions(userId);
            if (!permissions.isEmpty()) {
                userPermissions.put(userId, permissions);
            }
        }

        // 加载用户角色
        for (String userId : getStoredUserIds()) {
            Set<String> roles = permissionStorage.loadUserRoles(userId);
            if (!roles.isEmpty()) {
                userRoles.put(userId, roles);
            }
        }

        // 加载角色权限
        Set<String> roles = getStoredRoles();
        for (String role : roles) {
            Set<String> permissions = permissionStorage.loadRolePermissions(role);
            if (!permissions.isEmpty()) {
                rolePermissions.put(role, permissions);
            }
        }

        logger.debug("从存储加载权限数据: {} users, {} roles", 
            userPermissions.size(), rolePermissions.size());
    }

    /**
     * 获取存储中的所有用户ID
     * 
     * @return 用户ID集合
     */
    private Set<String> getStoredUserIds() {
        // 从存储中获取所有用户ID
        return permissionStorage.getAllUserIds();
    }

    /**
     * 获取存储中的所有角色
     * 
     * @return 角色集合
     */
    private Set<String> getStoredRoles() {
        // 从存储中获取所有角色
        return permissionStorage.getAllRoles();
    }

    @Override
    public boolean hasPermission(String userId, String permission) {
        if (userId == null || permission == null || permission.isEmpty()) {
            return false;
        }

        Set<String> permissions = getUserPermissions(userId);
        return permissions.contains(permission);
    }

    @Override
    public boolean hasAllPermissions(String userId, String... permissions) {
        if (userId == null || permissions == null || permissions.length == 0) {
            return false;
        }

        Set<String> userPermissions = getUserPermissions(userId);
        for (String permission : permissions) {
            if (!userPermissions.contains(permission)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean hasAnyPermission(String userId, String... permissions) {
        if (userId == null || permissions == null || permissions.length == 0) {
            return false;
        }

        Set<String> userPermissions = getUserPermissions(userId);
        for (String permission : permissions) {
            if (userPermissions.contains(permission)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean grantPermission(String userId, String permission) {
        if (userId == null || permission == null || permission.isEmpty()) {
            return false;
        }

        Set<String> permissions = userPermissions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet());
        boolean added = permissions.add(permission);
        if (added) {
            permissionStorage.saveUserPermissions(userId, permissions);
            logger.debug("授予用户权限: userId={}, permission={}", userId, permission);
        }
        return added;
    }

    @Override
    public boolean revokePermission(String userId, String permission) {
        if (userId == null || permission == null || permission.isEmpty()) {
            return false;
        }

        Set<String> permissions = userPermissions.get(userId);
        if (permissions != null) {
            boolean removed = permissions.remove(permission);
            if (removed) {
                permissionStorage.saveUserPermissions(userId, permissions);
                logger.debug("撤销用户权限: userId={}, permission={}", userId, permission);
            }
            return removed;
        }
        return false;
    }

    @Override
    public Set<String> getUserPermissions(String userId) {
        if (userId == null || userId.isEmpty()) {
            return Collections.emptySet();
        }

        Set<String> permissions = new HashSet<>();

        // 添加用户直接权限
        Set<String> directPermissions = userPermissions.get(userId);
        if (directPermissions != null) {
            permissions.addAll(directPermissions);
        }

        // 添加角色权限
        Set<String> roles = userRoles.get(userId);
        if (roles != null) {
            for (String role : roles) {
                Set<String> rolePerms = rolePermissions.get(role);
                if (rolePerms != null) {
                    permissions.addAll(rolePerms);
                }
            }
        }

        return Collections.unmodifiableSet(permissions);
    }

    @Override
    public boolean hasRole(String userId, String role) {
        if (userId == null || role == null || role.isEmpty()) {
            return false;
        }

        Set<String> roles = userRoles.get(userId);
        return roles != null && roles.contains(role);
    }

    @Override
    public boolean grantRole(String userId, String role) {
        if (userId == null || role == null || role.isEmpty()) {
            return false;
        }

        Set<String> roles = userRoles.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet());
        boolean added = roles.add(role);
        if (added) {
            permissionStorage.saveUserRoles(userId, roles);
            logger.debug("授予用户角色: userId={}, role={}", userId, role);
        }
        return added;
    }

    @Override
    public boolean revokeRole(String userId, String role) {
        if (userId == null || role == null || role.isEmpty()) {
            return false;
        }

        Set<String> roles = userRoles.get(userId);
        if (roles != null) {
            boolean removed = roles.remove(role);
            if (removed) {
                permissionStorage.saveUserRoles(userId, roles);
                logger.debug("撤销用户角色: userId={}, role={}", userId, role);
            }
            return removed;
        }
        return false;
    }

    @Override
    public Set<String> getUserRoles(String userId) {
        if (userId == null || userId.isEmpty()) {
            return Collections.emptySet();
        }

        Set<String> roles = userRoles.get(userId);
        return roles != null ? Collections.unmodifiableSet(new HashSet<>(roles)) : Collections.emptySet();
    }

    @Override
    public Set<String> getRolePermissions(String role) {
        if (role == null || role.isEmpty()) {
            return Collections.emptySet();
        }

        Set<String> permissions = rolePermissions.get(role);
        return permissions != null ? Collections.unmodifiableSet(new HashSet<>(permissions)) : Collections.emptySet();
    }

    @Override
    public boolean addPermissionToRole(String role, String permission) {
        if (role == null || role.isEmpty() || permission == null || permission.isEmpty()) {
            return false;
        }

        Set<String> permissions = rolePermissions.computeIfAbsent(role, k -> ConcurrentHashMap.newKeySet());
        boolean added = permissions.add(permission);
        if (added) {
            permissionStorage.saveRolePermissions(role, permissions);
            logger.debug("为角色添加权限: role={}, permission={}", role, permission);
        }
        return added;
    }

    @Override
    public boolean removePermissionFromRole(String role, String permission) {
        if (role == null || role.isEmpty() || permission == null || permission.isEmpty()) {
            return false;
        }

        Set<String> permissions = rolePermissions.get(role);
        if (permissions != null) {
            boolean removed = permissions.remove(permission);
            if (removed) {
                permissionStorage.saveRolePermissions(role, permissions);
                logger.debug("从角色移除权限: role={}, permission={}", role, permission);
            }
            return removed;
        }
        return false;
    }

    /**
     * 关闭权限管理器
     * 保存所有权限数据到存储
     */
    public void close() {
        permissionStorage.close();
        logger.info("权限管理器已关闭，数据已保存");
    }
}
