package com.weiransoft.woagent.core.security;

import java.util.Set;

/**
 * 权限存储接口
 * 定义权限数据的持久化操作
 * 
 * 功能特性：
 * - 持久化存储用户权限
 * - 持久化存储用户角色
 * - 持久化存储角色权限
 * - 加载和保存权限数据
 */
public interface PermissionStorage {

    /**
     * 保存用户权限
     * 
     * @param userId 用户ID
     * @param permissions 权限集合
     */
    void saveUserPermissions(String userId, Set<String> permissions);

    /**
     * 加载用户权限
     * 
     * @param userId 用户ID
     * @return 权限集合
     */
    Set<String> loadUserPermissions(String userId);

    /**
     * 保存用户角色
     * 
     * @param userId 用户ID
     * @param roles 角色集合
     */
    void saveUserRoles(String userId, Set<String> roles);

    /**
     * 加载用户角色
     * 
     * @param userId 用户ID
     * @return 角色集合
     */
    Set<String> loadUserRoles(String userId);

    /**
     * 保存角色权限
     * 
     * @param role 角色
     * @param permissions 权限集合
     */
    void saveRolePermissions(String role, Set<String> permissions);

    /**
     * 加载角色权限
     * 
     * @param role 角色
     * @return 权限集合
     */
    Set<String> loadRolePermissions(String role);

    /**
     * 初始化默认权限和角色
     */
    void initDefaultPermissions();

    /**
     * 关闭存储
     */
    void close();

    /**
     * 获取所有用户ID
     * 
     * @return 用户ID集合
     */
    Set<String> getAllUserIds();

    /**
     * 获取所有角色
     * 
     * @return 角色集合
     */
    Set<String> getAllRoles();
}
