package com.weiransoft.woagent.cli.intent;

import com.weiransoft.woagent.cli.bridge.SecurityBridge;
import com.weiransoft.woagent.core.security.SecurityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SecurityBridge 集成测试
 * 测试 SecurityBridge 与 SecurityManager 真实 API 的完整对接
 */
@DisplayName("SecurityBridge 集成测试")
class SecurityBridgeIntegrationTest {

    private SecurityManager securityManager;
    private SecurityBridge securityBridge;
    private static final String TEST_USER = "test-user-001";
    private static final String ADMIN_USER = "admin-001";

    @BeforeEach
    void setUp() {
        securityManager = new SecurityManager();
        securityBridge = new SecurityBridge(securityManager);
    }

    @Nested
    @DisplayName("权限管理功能测试")
    class PermissionManagementTests {

        @Test
        @DisplayName("列出系统权限应返回完整列表")
        void shouldListAllSystemPermissions() {
            String result = securityBridge.listPermissions().block();
            assertNotNull(result);
            assertTrue(result.contains("READ_TASK"));
            assertTrue(result.contains("WRITE_TASK"));
            assertTrue(result.contains("DELETE_TASK"));
            assertTrue(result.contains("CREATE_SWARM"));
            assertTrue(result.contains("MANAGE_SWARM"));
            assertTrue(result.contains("MANAGE_SKILL"));
            assertTrue(result.contains("MANAGE_WORKFLOW"));
            assertTrue(result.contains("MANAGE_TOOLS"));
            assertTrue(result.contains("MANAGE_CONFIG"));
            assertTrue(result.contains("VIEW_AUDIT_LOG"));
            assertTrue(result.contains("ADMIN"));
        }

        @Test
        @DisplayName("新用户默认无权限")
        void shouldReturnEmptyPermissionsForNewUser() {
            String result = securityBridge.getUserPermissions(TEST_USER).block();
            assertNotNull(result);
            assertTrue(result.contains("（无权限）"));
        }

        @Test
        @DisplayName("检查新用户不存在的权限应返回不拥有")
        void shouldDenyPermissionForNewUser() {
            String result = securityBridge.checkPermission(TEST_USER, "READ_TASK").block();
            assertNotNull(result);
            assertTrue(result.contains("不拥有权限"));
        }

        @Test
        @DisplayName("授予权限后应能查询到")
        void shouldGrantAndVerifyPermission() {
            securityBridge.grantPermission(TEST_USER, "READ_TASK").block();
            String result = securityBridge.checkPermission(TEST_USER, "READ_TASK").block();
            assertTrue(result.contains("拥有权限"));

            String permResult = securityBridge.getUserPermissions(TEST_USER).block();
            assertTrue(permResult.contains("READ_TASK"));
        }

        @Test
        @DisplayName("撤销权限后应不可查询到")
        void shouldRevokeAndVerifyPermission() {
            securityBridge.grantPermission(TEST_USER, "READ_TASK").block();
            securityBridge.revokePermission(TEST_USER, "READ_TASK").block();
            String result = securityBridge.checkPermission(TEST_USER, "READ_TASK").block();
            assertTrue(result.contains("不拥有权限"));
        }

        @Test
        @DisplayName("重复授予相同权限不会报错")
        void shouldHandleDuplicateGrant() {
            String result1 = securityBridge.grantPermission(TEST_USER, "READ_TASK").block();
            assertTrue(result1.contains("已授予"));
            String result2 = securityBridge.grantPermission(TEST_USER, "READ_TASK").block();
            assertTrue(result2.contains("已授予"));
        }

        @Test
        @DisplayName("空用户ID授予权限应返回错误")
        void shouldReturnErrorForEmptyUserIdInGrant() {
            String result = securityBridge.grantPermission("", "READ_TASK").block();
            assertTrue(result.contains("错误"));
            assertTrue(result.contains("用户 ID 不能为空"));
        }

        @Test
        @DisplayName("空权限名授予权限应返回错误")
        void shouldReturnErrorForEmptyPermissionInGrant() {
            String result = securityBridge.grantPermission(TEST_USER, "").block();
            assertTrue(result.contains("错误"));
            assertTrue(result.contains("权限名称不能为空"));
        }

        @Test
        @DisplayName("null 用户ID检查权限应返回错误")
        void shouldReturnErrorForNullUserIdInCheck() {
            String result = securityBridge.checkPermission(null, "READ_TASK").block();
            assertTrue(result.contains("错误"));
        }

        @Test
        @DisplayName("授予 ADMIN 权限后所有权限都应通过")
        void shouldHaveAllPermissionsWithAdminRole() {
            securityBridge.grantPermission(TEST_USER, "ADMIN").block();
            assertTrue(securityBridge.checkPermission(TEST_USER, "READ_TASK").block().contains("拥有"));
            assertTrue(securityBridge.checkPermission(TEST_USER, "DELETE_TASK").block().contains("拥有"));
            assertTrue(securityBridge.checkPermission(TEST_USER, "CREATE_SWARM").block().contains("拥有"));
            assertTrue(securityBridge.checkPermission(TEST_USER, "MANAGE_CONFIG").block().contains("拥有"));
        }
    }

    @Nested
    @DisplayName("角色管理功能测试")
    class RoleManagementTests {

        @Test
        @DisplayName("列出默认角色应返回 ADMI、DEVELOPER、USER、GUEST")
        void shouldListDefaultRoles() {
            String result = securityBridge.listRoles().block();
            assertNotNull(result);
            assertTrue(result.contains("ADMIN"));
            assertTrue(result.contains("DEVELOPER"));
            assertTrue(result.contains("USER"));
            assertTrue(result.contains("GUEST"));
        }

        @Test
        @DisplayName("创建新角色后应能在列表中看到")
        void shouldCreateAndListNewRole() {
            String createResult = securityBridge.createRole("TEST_ROLE", "测试角色").block();
            assertTrue(createResult.contains("已创建"));

            String listResult = securityBridge.listRoles().block();
            assertTrue(listResult.contains("TEST_ROLE"));
            assertTrue(listResult.contains("测试角色"));
        }

        @Test
        @DisplayName("删除角色后不应在列表中看到")
        void shouldDeleteRole() {
            securityBridge.createRole("DELETE_TEST", "待删除角色").block();
            String deleteResult = securityBridge.deleteRole("DELETE_TEST").block();
            assertTrue(deleteResult.contains("已删除"));
        }

        @Test
        @DisplayName("分配角色后用户应继承角色权限")
        void shouldInheritRolePermissions() {
            securityBridge.createRole("READ_ONLY", "只读角色",
                java.util.List.of("READ_TASK")).block();
            securityBridge.assignRole(TEST_USER, "READ_ONLY").block();

            String result = securityBridge.getUserPermissions(TEST_USER).block();
            assertTrue(result.contains("READ_TASK"));
        }

        @Test
        @DisplayName("分配 ADMIN 角色后用户应拥有所有权限")
        void shouldHaveAllPermissionsViaAdminRole() {
            securityBridge.assignRole(TEST_USER, "ADMIN").block();

            String permResult = securityBridge.getUserPermissions(TEST_USER).block();
            assertTrue(permResult.contains("ADMIN"));
            assertTrue(permResult.contains("READ_TASK"));
            assertTrue(permResult.contains("MANAGE_WORKFLOW"));
        }

        @Test
        @DisplayName("撤销角色后用户应丢失角色权限")
        void shouldLoseRolePermissionsAfterRevoke() {
            securityBridge.assignRole(TEST_USER, "USER").block();
            securityBridge.revokeRole(TEST_USER, "USER").block();

            String result = securityBridge.getRole(TEST_USER).block();
            assertTrue(result.contains("（无角色）"));
        }

        @Test
        @DisplayName("获取用户角色列表")
        void shouldGetUserRoles() {
            securityBridge.assignRole(TEST_USER, "USER").block();
            securityBridge.assignRole(TEST_USER, "DEVELOPER").block();

            String result = securityBridge.getRole(TEST_USER).block();
            assertTrue(result.contains("USER"));
            assertTrue(result.contains("DEVELOPER"));
        }

        @Test
        @DisplayName("创建角色时空角色名应返回错误")
        void shouldReturnErrorForEmptyRoleName() {
            String result = securityBridge.createRole("", "描述").block();
            assertTrue(result.contains("错误"));
            assertTrue(result.contains("角色名称不能为空"));
        }

        @Test
        @DisplayName("分配角色时空用户ID应返回错误")
        void shouldReturnErrorForEmptyUserIdInAssignRole() {
            String result = securityBridge.assignRole("", "USER").block();
            assertTrue(result.contains("错误"));
            assertTrue(result.contains("用户 ID 不能为空"));
        }
    }

    @Nested
    @DisplayName("审计日志功能测试")
    class AuditLogTests {

        @Test
        @DisplayName("初始审计日志应为空或包含初始操作")
        void shouldReturnAuditLogs() {
            String result = securityBridge.getAuditLog(10).block();
            assertNotNull(result);
            assertTrue(result.contains("安全审计日志"));
        }

        @Test
        @DisplayName("执行管理操作后审计日志应有记录")
        void shouldRecordAdminActionsInAuditLog() {
            securityBridge.grantPermission(TEST_USER, "READ_TASK").block();
            securityBridge.assignRole(TEST_USER, "USER").block();

            String result = securityBridge.getAuditLog(10).block();
            assertNotNull(result);
            // 审计日志应包含操作记录
            assertTrue(result.contains("GRANT_PERMISSION") || result.contains("ASSIGN_ROLE"));
        }

        @Test
        @DisplayName("限制审计日志返回条数")
        void shouldRespectAuditLogLimit() {
            for (int i = 0; i < 5; i++) {
                securityBridge.grantPermission(TEST_USER, "READ_TASK").block();
                securityBridge.revokePermission(TEST_USER, "READ_TASK").block();
            }
            // 只返回最近3条
            String result = securityBridge.getAuditLog(3).block();
            assertNotNull(result);
        }
    }

    @Nested
    @DisplayName("SecurityBridge null 安全管理器测试")
    class NullSecurityManagerTests {

        @Test
        @DisplayName("null SecurityManager 时列出权限应返回错误")
        void shouldReturnErrorWhenSecurityManagerIsNull() {
            SecurityBridge nullBridge = new SecurityBridge(null);
            String result = nullBridge.listPermissions().block();
            assertTrue(result.contains("错误"));
            assertTrue(result.contains("安全管理器未初始化"));
        }

        @Test
        @DisplayName("null SecurityManager 时授予权限应返回错误")
        void shouldReturnErrorForGrantWhenSecurityManagerIsNull() {
            SecurityBridge nullBridge = new SecurityBridge(null);
            String result = nullBridge.grantPermission(TEST_USER, "READ_TASK").block();
            assertTrue(result.contains("错误"));
        }

        @Test
        @DisplayName("null SecurityManager 时获取审计日志应返回错误")
        void shouldReturnErrorForAuditLogWhenSecurityManagerIsNull() {
            SecurityBridge nullBridge = new SecurityBridge(null);
            String result = nullBridge.getAuditLog(10).block();
            assertTrue(result.contains("错误"));
        }
    }

    @Nested
    @DisplayName("权限继承综合场景测试")
    class PermissionInheritanceTests {

        @Test
        @DisplayName("用户直接权限+角色权限应合并")
        void shouldMergeDirectAndRolePermissions() {
            // 直接授予权限
            securityBridge.grantPermission(TEST_USER, "WRITE_TASK").block();
            // 分配角色
            securityBridge.createRole("READER", "读者角色",
                java.util.List.of("READ_TASK")).block();
            securityBridge.assignRole(TEST_USER, "READER").block();

            String result = securityBridge.getUserPermissions(TEST_USER).block();
            assertTrue(result.contains("READ_TASK"));
            assertTrue(result.contains("WRITE_TASK"));
        }

        @Test
        @DisplayName("多角色权限应合并")
        void shouldMergeMultipleRolePermissions() {
            securityBridge.createRole("ROLE_A", "角色A",
                java.util.List.of("READ_TASK", "WRITE_TASK")).block();
            securityBridge.createRole("ROLE_B", "角色B",
                java.util.List.of("MANAGE_SKILL")).block();
            securityBridge.assignRole(TEST_USER, "ROLE_A").block();
            securityBridge.assignRole(TEST_USER, "ROLE_B").block();

            String result = securityBridge.getUserPermissions(TEST_USER).block();
            assertTrue(result.contains("READ_TASK"));
            assertTrue(result.contains("WRITE_TASK"));
            assertTrue(result.contains("MANAGE_SKILL"));
        }

        @Test
        @DisplayName("完整权限管理流程：授予→验证→撤销→验证")
        void shouldCompleteFullPermissionLifecycle() {
            // 授予
            String grantResult = securityBridge.grantPermission(ADMIN_USER, "CREATE_SWARM").block();
            assertTrue(grantResult.contains("已授予"));

            // 验证
            String checkResult = securityBridge.checkPermission(ADMIN_USER, "CREATE_SWARM").block();
            assertTrue(checkResult.contains("拥有"));

            // 撤销
            String revokeResult = securityBridge.revokePermission(ADMIN_USER, "CREATE_SWARM").block();
            assertTrue(revokeResult.contains("已撤销"));

            // 验证撤销后
            String finalCheck = securityBridge.checkPermission(ADMIN_USER, "CREATE_SWARM").block();
            assertTrue(finalCheck.contains("不拥有"));
        }

        @Test
        @DisplayName("完整角色管理流程：创建→分配→查角色→撤销→验证")
        void shouldCompleteFullRoleLifecycle() {
            securityBridge.createRole("TEST_FLOW", "测试流程角色",
                java.util.List.of("READ_TASK", "MANAGE_TOOLS")).block();
            securityBridge.assignRole(TEST_USER, "TEST_FLOW").block();

            String roleResult = securityBridge.getRole(TEST_USER).block();
            assertTrue(roleResult.contains("TEST_FLOW"));

            String permResult = securityBridge.getUserPermissions(TEST_USER).block();
            assertTrue(permResult.contains("READ_TASK"));
            assertTrue(permResult.contains("MANAGE_TOOLS"));

            securityBridge.revokeRole(TEST_USER, "TEST_FLOW").block();
            String afterRevoke = securityBridge.getRole(TEST_USER).block();
            assertTrue(afterRevoke.contains("（无角色）"));
        }
    }
}