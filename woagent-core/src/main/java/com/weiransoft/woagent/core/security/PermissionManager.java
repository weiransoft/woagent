package com.weiransoft.woagent.core.security;

import java.util.Set;

/**
 * 权限管理器接口
 * 定义权限检查和管理的核心方法
 * 
 * 功能特性：
 * - 权限检查：验证用户是否拥有指定权限
 * - 权限授予：授予用户指定权限
 * - 权限撤销：撤销用户指定权限
 * - 角色管理：管理用户角色和角色权限
 * 
 * 使用场景：
 * - SoulManager 在执行敏感操作前进行权限检查
 * - SoulEngine 在访问受限资源时进行权限验证
 * - 应用启动时初始化默认权限和角色
 */
public interface PermissionManager {

    /**
     * 检查用户是否拥有指定权限
     * 
     * @param userId 用户 ID
     * @param permission 权限标识符
     * @return 如果拥有权限返回 true，否则返回 false
     */
    boolean hasPermission(String userId, String permission);

    /**
     * 检查用户是否拥有所有指定权限（AND 逻辑）
     * 
     * @param userId 用户 ID
     * @param permissions 权限标识符数组
     * @return 如果拥有所有权限返回 true，否则返回 false
     */
    boolean hasAllPermissions(String userId, String... permissions);

    /**
     * 检查用户是否拥有至少一个指定权限（OR 逻辑）
     * 
     * @param userId 用户 ID
     * @param permissions 权限标识符数组
     * @return 如果拥有至少一个权限返回 true，否则返回 false
     */
    boolean hasAnyPermission(String userId, String... permissions);

    /**
     * 授予用户指定权限
     * 
     * @param userId 用户 ID
     * @param permission 权限标识符
     * @return 如果授予成功返回 true，否则返回 false
     */
    boolean grantPermission(String userId, String permission);

    /**
     * 撤销用户指定权限
     * 
     * @param userId 用户 ID
     * @param permission 权限标识符
     * @return 如果撤销成功返回 true，否则返回 false
     */
    boolean revokePermission(String userId, String permission);

    /**
     * 获取用户的所有权限
     * 
     * @param userId 用户 ID
     * @return 用户权限集合
     */
    Set<String> getUserPermissions(String userId);

    /**
     * 检查用户是否拥有指定角色
     * 
     * @param userId 用户 ID
     * @param role 角色标识符
     * @return 如果拥有角色返回 true，否则返回 false
     */
    boolean hasRole(String userId, String role);

    /**
     * 授予用户指定角色
     * 
     * @param userId 用户 ID
     * @param role 角色标识符
     * @return 如果授予成功返回 true，否则返回 false
     */
    boolean grantRole(String userId, String role);

    /**
     * 撤销用户指定角色
     * 
     * @param userId 用户 ID
     * @param role 角色标识符
     * @return 如果撤销成功返回 true，否则返回 false
     */
    boolean revokeRole(String userId, String role);

    /**
     * 获取用户的所有角色
     * 
     * @param userId 用户 ID
     * @return 用户角色集合
     */
    Set<String> getUserRoles(String userId);

    /**
     * 获取角色的所有权限
     * 
     * @param role 角色标识符
     * @return 角色权限集合
     */
    Set<String> getRolePermissions(String role);

    /**
     * 为角色添加权限
     * 
     * @param role 角色标识符
     * @param permission 权限标识符
     * @return 如果添加成功返回 true，否则返回 false
     */
    boolean addPermissionToRole(String role, String permission);

    /**
     * 从角色移除权限
     * 
     * @param role 角色标识符
     * @param permission 权限标识符
     * @return 如果移除成功返回 true，否则返回 false
     */
    boolean removePermissionFromRole(String role, String permission);
}
