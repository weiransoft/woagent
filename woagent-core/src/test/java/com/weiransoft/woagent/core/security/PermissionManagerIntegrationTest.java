package com.weiransoft.woagent.core.security;

import com.weiransoft.woagent.core.test.AbstractCoreIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 权限管理器集成测试
 * 
 * 测试内容：
 * 1. 用户权限管理
 * 2. 用户角色管理
 * 3. 角色权限管理
 * 4. 权限检查功能
 */
@ActiveProfiles("test")
@DisplayName("PermissionManager 集成测试")
class PermissionManagerIntegrationTest extends AbstractCoreIntegrationTest {

    @Autowired
    private PermissionManager permissionManager;

    private String testUserId;

    @BeforeEach
    @Override
    public void setUp() {
        super.setUp();
        testUserId = "test-user-" + System.currentTimeMillis();
        logger.info("测试用户 ID: {}", testUserId);
    }

    @Test
    @DisplayName("授予和检查用户权限")
    void testGrantAndCheckUserPermission() {
        String permission = "tool:execute";
        
        // 授予权限
        boolean granted = permissionManager.grantPermission(testUserId, permission);
        assertTrue(granted, "应成功授予权限");
        
        // 检查权限
        boolean hasPermission = permissionManager.hasPermission(testUserId, permission);
        assertTrue(hasPermission, "用户应拥有该权限");
        
        // 再次授予权限应返回 false
        boolean duplicateGranted = permissionManager.grantPermission(testUserId, permission);
        assertFalse(duplicateGranted, "重复授予权限应返回 false");
        
        logger.info("用户权限授予和检查测试通过: userId={}, permission={}", testUserId, permission);
    }

    @Test
    @DisplayName("撤销用户权限")
    void testRevokeUserPermission() {
        String permission = "tool:execute";
        
        // 先授予权限
        permissionManager.grantPermission(testUserId, permission);
        
        // 撤销权限
        boolean revoked = permissionManager.revokePermission(testUserId, permission);
        assertTrue(revoked, "应成功撤销权限");
        
        // 再次检查权限
        boolean hasPermission = permissionManager.hasPermission(testUserId, permission);
        assertFalse(hasPermission, "用户不应再拥有该权限");
        
        // 再次撤销应返回 false
        boolean duplicateRevoked = permissionManager.revokePermission(testUserId, permission);
        assertFalse(duplicateRevoked, "重复撤销权限应返回 false");
        
        logger.info("用户权限撤销测试通过: userId={}, permission={}", testUserId, permission);
    }

    @Test
    @DisplayName("获取用户所有权限")
    void testGetUserPermissions() {
        String[] permissions = {"tool:execute", "tool:read", "tool:write"};
        
        // 授予多个权限
        for (String permission : permissions) {
            permissionManager.grantPermission(testUserId, permission);
        }
        
        // 获取用户权限
        Set<String> userPermissions = permissionManager.getUserPermissions(testUserId);
        
        assertNotNull(userPermissions, "用户权限集合不应为空");
        assertEquals(3, userPermissions.size(), "应有 3 个权限");
        
        for (String permission : permissions) {
            assertTrue(userPermissions.contains(permission), "应包含权限: " + permission);
        }
        
        logger.info("获取用户权限测试通过: userId={}, permissions={}", testUserId, userPermissions);
    }

    @Test
    @DisplayName("检查所有权限(AND 逻辑)")
    void testHasAllPermissions() {
        String[] permissions = {"tool:execute", "tool:read"};
        
        // 授予部分权限
        permissionManager.grantPermission(testUserId, permissions[0]);
        
        // 检查所有权限
        boolean hasAll = permissionManager.hasAllPermissions(testUserId, permissions);
        assertFalse(hasAll, "不应拥有所有权限");
        
        // 授予剩余权限
        permissionManager.grantPermission(testUserId, permissions[1]);
        
        // 再次检查
        hasAll = permissionManager.hasAllPermissions(testUserId, permissions);
        assertTrue(hasAll, "应拥有所有权限");
        
        logger.info("所有权限检查测试通过: userId={}, permissions={}", testUserId, permissions);
    }

    @Test
    @DisplayName("检查任一权限(OR 逻辑)")
    void testHasAnyPermission() {
        String[] permissions = {"tool:execute", "tool:read"};
        
        // 只授予一个权限
        permissionManager.grantPermission(testUserId, permissions[0]);
        
        // 检查任一权限
        boolean hasAny = permissionManager.hasAnyPermission(testUserId, permissions);
        assertTrue(hasAny, "应拥有至少一个权限");
        
        // 检查不存在的权限
        boolean hasNone = permissionManager.hasAnyPermission(testUserId, "nonexistent:permission");
        assertFalse(hasNone, "不应拥有不存在的权限");
        
        logger.info("任一权限检查测试通过: userId={}, permissions={}", testUserId, permissions);
    }

    @Test
    @DisplayName("授予和检查用户角色")
    void testGrantAndCheckUserRole() {
        String role = "admin";
        
        // 授予角色
        boolean granted = permissionManager.grantRole(testUserId, role);
        assertTrue(granted, "应成功授予角色");
        
        // 检查角色
        boolean hasRole = permissionManager.hasRole(testUserId, role);
        assertTrue(hasRole, "用户应拥有该角色");
        
        // 再次授予应返回 false
        boolean duplicateGranted = permissionManager.grantRole(testUserId, role);
        assertFalse(duplicateGranted, "重复授予角色应返回 false");
        
        logger.info("用户角色授予和检查测试通过: userId={}, role={}", testUserId, role);
    }

    @Test
    @DisplayName("撤销用户角色")
    void testRevokeUserRole() {
        String role = "admin";
        
        // 先授予角色
        permissionManager.grantRole(testUserId, role);
        
        // 撤销角色
        boolean revoked = permissionManager.revokeRole(testUserId, role);
        assertTrue(revoked, "应成功撤销角色");
        
        // 再次检查角色
        boolean hasRole = permissionManager.hasRole(testUserId, role);
        assertFalse(hasRole, "用户不应再拥有该角色");
        
        logger.info("用户角色撤销测试通过: userId={}, role={}", testUserId, role);
    }

    @Test
    @DisplayName("获取用户所有角色")
    void testGetUserRoles() {
        String[] roles = {"admin", "user", "guest"};
        
        // 授予多个角色
        for (String role : roles) {
            permissionManager.grantRole(testUserId, role);
        }
        
        // 获取用户角色
        Set<String> userRoles = permissionManager.getUserRoles(testUserId);
        
        assertNotNull(userRoles, "用户角色集合不应为空");
        assertEquals(3, userRoles.size(), "应有 3 个角色");
        
        for (String role : roles) {
            assertTrue(userRoles.contains(role), "应包含角色: " + role);
        }
        
        logger.info("获取用户角色测试通过: userId={}, roles={}", testUserId, userRoles);
    }

    @Test
    @DisplayName("为角色添加权限")
    void testAddPermissionToRole() {
        String role = "admin";
        String permission = "tool:execute";
        
        // 为角色添加权限
        boolean added = permissionManager.addPermissionToRole(role, permission);
        assertTrue(added, "应成功添加权限到角色");
        
        // 检查角色权限
        Set<String> rolePermissions = permissionManager.getRolePermissions(role);
        assertTrue(rolePermissions.contains(permission), "角色应包含该权限");
        
        // 再次添加应返回 false
        boolean duplicateAdded = permissionManager.addPermissionToRole(role, permission);
        assertFalse(duplicateAdded, "重复添加权限应返回 false");
        
        logger.info("角色权限添加测试通过: role={}, permission={}", role, permission);
    }

    @Test
    @DisplayName("从角色移除权限")
    void testRemovePermissionFromRole() {
        String role = "admin";
        String permission = "tool:execute";
        
        // 先添加权限
        permissionManager.addPermissionToRole(role, permission);
        
        // 移除权限
        boolean removed = permissionManager.removePermissionFromRole(role, permission);
        assertTrue(removed, "应成功移除权限");
        
        // 检查角色权限
        Set<String> rolePermissions = permissionManager.getRolePermissions(role);
        assertFalse(rolePermissions.contains(permission), "角色不应再包含该权限");
        
        logger.info("角色权限移除测试通过: role={}, permission={}", role, permission);
    }

    @Test
    @DisplayName("角色权限自动授予用户")
    void testRolePermissionInheritance() {
        String role = "admin";
        String permission = "tool:execute";
        String userId = "user-" + System.currentTimeMillis();
        
        // 为角色添加权限
        permissionManager.addPermissionToRole(role, permission);
        
        // 授予用户角色
        permissionManager.grantRole(userId, role);
        
        // 检查用户是否拥有角色权限
        boolean hasPermission = permissionManager.hasPermission(userId, permission);
        assertTrue(hasPermission, "用户应通过角色拥有该权限");
        
        // 获取用户权限
        Set<String> userPermissions = permissionManager.getUserPermissions(userId);
        assertTrue(userPermissions.contains(permission), "用户权限应包含角色权限");
        
        logger.info("角色权限继承测试通过: userId={}, role={}, permission={}", 
                   userId, role, permission);
    }

    @Test
    @DisplayName("撤销用户角色后权限自动移除")
    void testRolePermissionRemovalOnRoleRevoke() {
        String role = "admin";
        String permission = "tool:execute";
        String userId = "user-" + System.currentTimeMillis();
        
        // 为角色添加权限
        permissionManager.addPermissionToRole(role, permission);
        
        // 授予用户角色
        permissionManager.grantRole(userId, role);
        
        // 撤销用户角色
        permissionManager.revokeRole(userId, role);
        
        // 检查用户是否不再拥有角色权限
        boolean hasPermission = permissionManager.hasPermission(userId, permission);
        assertFalse(hasPermission, "撤销角色后用户不应再拥有该权限");
        
        logger.info("撤销角色后权限移除测试通过: userId={}, role={}", userId, role);
    }

    @Test
    @DisplayName("空用户 ID 处理")
    void testNullUserId() {
        String permission = "tool:execute";
        String role = "admin";
        
        // 检查权限
        boolean hasPermission = permissionManager.hasPermission(null, permission);
        assertFalse(hasPermission, "空用户 ID 应返回 false");
        
        // 检查角色
        boolean hasRole = permissionManager.hasRole(null, role);
        assertFalse(hasRole, "空用户 ID 应返回 false");
        
        // 获取权限
        Set<String> permissions = permissionManager.getUserPermissions(null);
        assertNotNull(permissions, "空用户 ID 应返回空集合");
        assertTrue(permissions.isEmpty(), "空用户 ID 应返回空集合");
        
        // 获取角色
        Set<String> roles = permissionManager.getUserRoles(null);
        assertNotNull(roles, "空用户 ID 应返回空集合");
        assertTrue(roles.isEmpty(), "空用户 ID 应返回空集合");
        
        logger.info("空用户 ID 处理测试通过");
    }

    @Test
    @DisplayName("空权限/角色 ID 处理")
    void testNullPermissionAndRole() {
        String userId = "user-" + System.currentTimeMillis();
        
        // 检查空权限
        boolean hasPermission = permissionManager.hasPermission(userId, null);
        assertFalse(hasPermission, "空权限 ID 应返回 false");
        
        // 检查空角色
        boolean hasRole = permissionManager.hasRole(userId, null);
        assertFalse(hasRole, "空角色 ID 应返回 false");
        
        // 获取空权限
        Set<String> permissions = permissionManager.getRolePermissions(null);
        assertNotNull(permissions, "空角色 ID 应返回空集合");
        assertTrue(permissions.isEmpty(), "空角色 ID 应返回空集合");
        
        logger.info("空权限/角色 ID 处理测试通过");
    }

    @Test
    @DisplayName("多用户权限隔离")
    void testUserPermissionIsolation() {
        String userId1 = "user1-" + System.currentTimeMillis();
        String userId2 = "user2-" + System.currentTimeMillis();
        String permission = "tool:execute";
        
        // 只授予用户1权限
        permissionManager.grantPermission(userId1, permission);
        
        // 用户1 应拥有权限
        boolean hasPermission1 = permissionManager.hasPermission(userId1, permission);
        assertTrue(hasPermission1, "用户1 应拥有权限");
        
        // 用户2 不应拥有权限
        boolean hasPermission2 = permissionManager.hasPermission(userId2, permission);
        assertFalse(hasPermission2, "用户2 不应拥有权限");
        
        logger.info("多用户权限隔离测试通过: userId1={}, userId2={}, permission={}", 
                   userId1, userId2, permission);
    }
}
