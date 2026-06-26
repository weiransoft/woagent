package com.weiransoft.woagent.core.security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SecurityManager 核心功能集成测试
 *
 * 测试认证、权限管理、角色管理、审计日志等功能的完整链路
 */
@DisplayName("SecurityManager 集成测试")
class SecurityManagerIntegrationTest {

    private SecurityManager securityManager;
    private static final String TEST_USER = "test-user-001";

    @BeforeEach
    void setUp() {
        securityManager = new SecurityManager();
    }

    @Nested
    @DisplayName("认证功能测试")
    class AuthenticationTests {

        @Test
        @DisplayName("生成 UUID 应返回非空字符串")
        void shouldGenerateUUID() {
            String uuid = securityManager.generateUUID();
            assertNotNull(uuid);
            assertFalse(uuid.isEmpty());
            assertEquals(36, uuid.length());
            assertNotEquals(uuid, securityManager.generateUUID());
        }

        @Test
        @DisplayName("加密密码应返回非空结果")
        void shouldEncryptPassword() {
            String encrypted = securityManager.encryptPassword("test123").block();
            assertNotNull(encrypted);
            assertFalse(encrypted.isEmpty());
        }

        @Test
        @DisplayName("验证正确密码应返回 true")
        void shouldVerifyCorrectPassword() {
            String encrypted = securityManager.encryptPassword("test123").block();
            Boolean result = securityManager.verifyPassword("test123", encrypted).block();
            assertTrue(result);
        }

        @Test
        @DisplayName("验证错误密码应返回 false")
        void shouldVerifyWrongPassword() {
            String encrypted = securityManager.encryptPassword("test123").block();
            Boolean result = securityManager.verifyPassword("wrong_pass", encrypted).block();
            assertFalse(result);
        }

        @Test
        @DisplayName("生成令牌应返回非空字符串")
        void shouldGenerateToken() {
            String token = securityManager.generateToken(TEST_USER).block();
            assertNotNull(token);
            assertFalse(token.isEmpty());
            assertTrue(token.length() > 20);
        }

        @Test
        @DisplayName("验证有效令牌应返回 true")
        void shouldVerifyValidToken() {
            String token = securityManager.generateToken(TEST_USER).block();
            Boolean result = securityManager.verifyToken(token).block();
            assertTrue(result);
        }

        @Test
        @DisplayName("从令牌提取用户 ID")
        void shouldExtractUserIdFromToken() {
            String token = securityManager.generateToken(TEST_USER).block();
            String userId = securityManager.getUserIdFromToken(token).block();
            assertEquals(TEST_USER, userId);
        }
    }

    @Nested
    @DisplayName("权限管理功能测试")
    class PermissionManagementTests {

        @Test
        @DisplayName("列出系统权限应返回完整列表")
        void shouldListAllSystemPermissions() {
            List<String> permissions = securityManager.listPermissions().block();
            assertNotNull(permissions);
            assertFalse(permissions.isEmpty());
            assertTrue(permissions.contains("ADMIN"));
            assertTrue(permissions.contains("READ_TASK"));
            assertTrue(permissions.contains("WRITE_TASK"));
            assertEquals(11, permissions.size());
        }

        @Test
        @DisplayName("授予权限后应有记录")
        void shouldGrantPermission() {
            Boolean result = securityManager.grantPermission(TEST_USER, "READ_TASK").block();
            assertTrue(result);

            List<String> permissions = securityManager.getUserPermissions(TEST_USER).block();
            assertTrue(permissions.contains("READ_TASK"));
        }

        @Test
        @DisplayName("撤销权限后应消失")
        void shouldRevokePermission() {
            securityManager.grantPermission(TEST_USER, "WRITE_TASK").block();
            securityManager.revokePermission(TEST_USER, "WRITE_TASK").block();

            List<String> permissions = securityManager.getUserPermissions(TEST_USER).block();
            assertFalse(permissions.contains("WRITE_TASK"));
        }

        @Test
        @DisplayName("检查权限功能")
        void shouldCheckPermission() {
            securityManager.grantPermission(TEST_USER, "DELETE_TASK").block();
            assertTrue(securityManager.hasPermission(TEST_USER, "DELETE_TASK").block());
            assertFalse(securityManager.hasPermission(TEST_USER, "CREATE_SWARM").block());
        }

        @Test
        @DisplayName("ADMIN 权限拥有所有权限")
        void shouldHaveAllPermissionsWithAdmin() {
            securityManager.grantPermission(TEST_USER, "ADMIN").block();
            assertTrue(securityManager.hasPermission(TEST_USER, "READ_TASK").block());
            assertTrue(securityManager.hasPermission(TEST_USER, "DELETE_TASK").block());
            assertTrue(securityManager.hasPermission(TEST_USER, "MANAGE_CONFIG").block());
        }

        @Test
        @DisplayName("空用户 ID 授予权限应抛异常")
        void shouldThrowOnEmptyUserIdGrant() {
            assertThrows(IllegalArgumentException.class, () ->
                securityManager.grantPermission("", "READ_TASK").block());
        }

        @Test
        @DisplayName("空权限名授予权限应抛异常")
        void shouldThrowOnEmptyPermissionGrant() {
            assertThrows(IllegalArgumentException.class, () ->
                securityManager.grantPermission(TEST_USER, "").block());
        }
    }

    @Nested
    @DisplayName("角色管理功能测试")
    class RoleManagementTests {

        @Test
        @DisplayName("默认角色列表")
        void shouldListDefaultRoles() {
            List<SecurityManager.RoleDefinition> roles = securityManager.listRoles().block();
            assertNotNull(roles);
            assertEquals(4, roles.size());
            assertTrue(roles.stream().anyMatch(r -> r.getName().equals("ADMIN")));
            assertTrue(roles.stream().anyMatch(r -> r.getName().equals("DEVELOPER")));
            assertTrue(roles.stream().anyMatch(r -> r.getName().equals("USER")));
            assertTrue(roles.stream().anyMatch(r -> r.getName().equals("GUEST")));
        }

        @Test
        @DisplayName("默认 ADMIN 角色拥有所有权限")
        void shouldAdminRoleHaveAllPermissions() {
            List<SecurityManager.RoleDefinition> roles = securityManager.listRoles().block();
            var adminRole = roles.stream()
                .filter(r -> r.getName().equals("ADMIN"))
                .findFirst().orElse(null);
            assertNotNull(adminRole);
            assertEquals(11, adminRole.getPermissions().size());
        }

        @Test
        @DisplayName("创建自定义角色")
        void shouldCreateCustomRole() {
            List<String> permissions = List.of("READ_TASK", "WRITE_TASK", "MANAGE_SKILL");
            Boolean result = securityManager.createRole("CUSTOM_ROLE", "自定义角色", permissions).block();
            assertTrue(result);

            List<SecurityManager.RoleDefinition> roles = securityManager.listRoles().block();
            assertTrue(roles.stream().anyMatch(r -> r.getName().equals("CUSTOM_ROLE")));
        }

        @Test
        @DisplayName("删除角色")
        void shouldDeleteRole() {
            securityManager.createRole("TEMP_ROLE", "临时角色", List.of("READ_TASK")).block();
            Boolean result = securityManager.deleteRole("TEMP_ROLE").block();
            assertTrue(result);

            List<SecurityManager.RoleDefinition> roles = securityManager.listRoles().block();
            assertFalse(roles.stream().anyMatch(r -> r.getName().equals("TEMP_ROLE")));
        }

        @Test
        @DisplayName("为用户分配角色")
        void shouldAssignRoleToUser() {
            securityManager.createRole("REVIEWER", "审核员", List.of("READ_TASK", "WRITE_TASK")).block();
            securityManager.assignRole(TEST_USER, "REVIEWER").block();

            List<String> userRoles = securityManager.getUserRoles(TEST_USER).block();
            assertTrue(userRoles.contains("REVIEWER"));

            List<String> permissions = securityManager.getUserPermissions(TEST_USER).block();
            assertTrue(permissions.contains("READ_TASK"));
            assertTrue(permissions.contains("WRITE_TASK"));
        }

        @Test
        @DisplayName("撤销用户角色")
        void shouldRevokeRoleFromUser() {
            securityManager.assignRole(TEST_USER, "USER").block();
            securityManager.revokeRole(TEST_USER, "USER").block();

            List<String> userRoles = securityManager.getUserRoles(TEST_USER).block();
            assertFalse(userRoles.contains("USER"));
        }

        @Test
        @DisplayName("分配多个角色后权限应合并")
        void shouldMergeMultipleRolePermissions() {
            securityManager.createRole("ROLE_A", "角色A", List.of("READ_TASK")).block();
            securityManager.createRole("ROLE_B", "角色B", List.of("WRITE_TASK", "MANAGE_TOOLS")).block();
            securityManager.assignRole(TEST_USER, "ROLE_A").block();
            securityManager.assignRole(TEST_USER, "ROLE_B").block();

            List<String> permissions = securityManager.getUserPermissions(TEST_USER).block();
            assertTrue(permissions.contains("READ_TASK"));
            assertTrue(permissions.contains("WRITE_TASK"));
            assertTrue(permissions.contains("MANAGE_TOOLS"));
        }
    }

    @Nested
    @DisplayName("审计日志功能测试")
    class AuditLogTests {

        @Test
        @DisplayName("获取审计日志")
        void shouldGetAuditLogs() {
            // 执行一些操作产生日志
            securityManager.grantPermission(TEST_USER, "READ_TASK").block();
            securityManager.assignRole(TEST_USER, "USER").block();

            List<SecurityManager.AuditLogEntry> logs = securityManager.getAuditLogs(10).block();
            assertNotNull(logs);
            assertFalse(logs.isEmpty(), "操作后应有审计日志");
        }

        @Test
        @DisplayName("限制审计日志返回条数")
        void shouldRespectAuditLogLimit() {
            for (int i = 0; i < 10; i++) {
                securityManager.grantPermission(TEST_USER, "READ_TASK").block();
                securityManager.revokePermission(TEST_USER, "READ_TASK").block();
            }

            List<SecurityManager.AuditLogEntry> logs = securityManager.getAuditLogs(5).block();
            assertNotNull(logs);
            assertTrue(logs.size() <= 5);
        }

        @Test
        @DisplayName("审计日志条目包含必要信息")
        void shouldContainRequiredInfo() {
            securityManager.grantPermission(TEST_USER, "CREATE_SWARM").block();

            List<SecurityManager.AuditLogEntry> logs = securityManager.getAuditLogs(1).block();
            assertNotNull(logs);
            assertEquals(1, logs.size());

            SecurityManager.AuditLogEntry entry = logs.get(0);
            assertNotNull(entry.getTimestamp());
            assertNotNull(entry.getAction());
            assertNotNull(entry.getUserId());
            assertNotNull(entry.getDetail());
            assertNotNull(entry.toString());
        }
    }

    @Nested
    @DisplayName("综合场景测试")
    class ComprehensiveScenarioTests {

        @Test
        @DisplayName("完整认证和授权流程")
        void shouldCompleteAuthAndAuthorizationFlow() {
            // 1. 认证
            String password = "secure_password_123";
            String encrypted = securityManager.encryptPassword(password).block();
            assertTrue(encrypted.length() > 0);
            assertTrue(securityManager.verifyPassword(password, encrypted).block());

            // 2. 颁发令牌
            String token = securityManager.generateToken(TEST_USER).block();
            assertTrue(securityManager.verifyToken(token).block());
            assertEquals(TEST_USER, securityManager.getUserIdFromToken(token).block());

            // 3. 初始权限为空
            List<String> initialPermissions = securityManager.getUserPermissions(TEST_USER).block();
            assertTrue(initialPermissions.isEmpty());

            // 4. 通过角色授权
            securityManager.createRole("ENGINEER", "工程师",
                List.of("READ_TASK", "WRITE_TASK", "MANAGE_TOOLS", "MANAGE_SKILL")).block();
            securityManager.assignRole(TEST_USER, "ENGINEER").block();

            // 5. 直接授予额外权限
            securityManager.grantPermission(TEST_USER, "MANAGE_WORKFLOW").block();

            // 6. 验证合并后的权限
            List<String> allPermissions = securityManager.getUserPermissions(TEST_USER).block();
            assertTrue(allPermissions.contains("READ_TASK"));
            assertTrue(allPermissions.contains("WRITE_TASK"));
            assertTrue(allPermissions.contains("MANAGE_TOOLS"));
            assertTrue(allPermissions.contains("MANAGE_SKILL"));
            assertTrue(allPermissions.contains("MANAGE_WORKFLOW"));
            assertTrue(allPermissions.size() >= 5);

            // 7. 验证权限检查
            assertTrue(securityManager.hasPermission(TEST_USER, "READ_TASK").block());
            assertTrue(securityManager.hasPermission(TEST_USER, "MANAGE_WORKFLOW").block());
            assertFalse(securityManager.hasPermission(TEST_USER, "ADMIN").block());

            // 8. 验证审计日志
            List<SecurityManager.AuditLogEntry> auditLogs =
                securityManager.getAuditLogs(20).block();
            assertTrue(auditLogs.size() >= 3);
        }
    }
}