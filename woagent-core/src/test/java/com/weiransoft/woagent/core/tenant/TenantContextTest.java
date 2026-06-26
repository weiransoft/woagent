package com.weiransoft.woagent.core.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import reactor.util.context.Context;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TenantContext 单元测试
 * 
 * 测试租户上下文的 ThreadLocal 和 Reactor Context 双重策略：
 * 1. ThreadLocal 操作：set、get、clear、hasCurrentTenant
 * 2. Reactor Context 操作：getTenantFromContext
 * 3. 边界条件：null、空字符串、默认值降级
 * 4. 线程安全：executeWithTenant 的上下文恢复
 * 5. 工具类保护：私有构造函数
 * 
 * @author woagent
 */
@DisplayName("TenantContext 单元测试")
class TenantContextTest {

    @BeforeEach
    void setUp() {
        // 每个测试前确保上下文已清理
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        // 每个测试后清理上下文，防止污染其他测试
        TenantContext.clear();
    }

    @Nested
    @DisplayName("ThreadLocal 基本操作")
    class ThreadLocalOperations {

        @Test
        @DisplayName("设置并获取租户ID - 正常流程")
        void setAndGetTenantId_shouldWorkCorrectly() {
            TenantContext.setCurrentTenant("tenant-001");
            assertEquals("tenant-001", TenantContext.getCurrentTenant());
        }

        @Test
        @DisplayName("未设置租户ID时返回默认租户")
        void getCurrentTenant_whenNotSet_shouldReturnDefault() {
            assertEquals(TenantContext.DEFAULT_TENANT, TenantContext.getCurrentTenant());
        }

        @Test
        @DisplayName("清除租户ID后返回默认租户")
        void clear_shouldResetToDefault() {
            TenantContext.setCurrentTenant("tenant-001");
            TenantContext.clear();
            assertEquals(TenantContext.DEFAULT_TENANT, TenantContext.getCurrentTenant());
        }

        @Test
        @DisplayName("设置null租户ID应抛出异常")
        void setCurrentTenant_withNull_shouldThrowException() {
            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> TenantContext.setCurrentTenant(null)
            );
            assertTrue(exception.getMessage().contains("租户ID"));
        }

        @Test
        @DisplayName("设置空字符串租户ID应抛出异常")
        void setCurrentTenant_withEmptyString_shouldThrowException() {
            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> TenantContext.setCurrentTenant("")
            );
            assertTrue(exception.getMessage().contains("租户ID"));
        }

        @Test
        @DisplayName("设置空白字符串租户ID应抛出异常")
        void setCurrentTenant_withBlankString_shouldThrowException() {
            IllegalArgumentException exception = assertThrows(
                    IllegalArgumentException.class,
                    () -> TenantContext.setCurrentTenant("   ")
            );
            assertTrue(exception.getMessage().contains("租户ID"));
        }

        @Test
        @DisplayName("多次设置租户ID应覆盖之前的值")
        void setCurrentTenant_multipleTimes_shouldOverride() {
            TenantContext.setCurrentTenant("tenant-001");
            TenantContext.setCurrentTenant("tenant-002");
            assertEquals("tenant-002", TenantContext.getCurrentTenant());
        }
    }

    @Nested
    @DisplayName("hasCurrentTenant 检查")
    class HasCurrentTenant {

        @Test
        @DisplayName("设置租户后 hasCurrentTenant 返回 true")
        void hasCurrentTenant_whenSet_shouldReturnTrue() {
            TenantContext.setCurrentTenant("tenant-001");
            assertTrue(TenantContext.hasCurrentTenant());
        }

        @Test
        @DisplayName("未设置租户时 hasCurrentTenant 返回 false")
        void hasCurrentTenant_whenNotSet_shouldReturnFalse() {
            assertFalse(TenantContext.hasCurrentTenant());
        }

        @Test
        @DisplayName("清除租户后 hasCurrentTenant 返回 false")
        void hasCurrentTenant_afterClear_shouldReturnFalse() {
            TenantContext.setCurrentTenant("tenant-001");
            TenantContext.clear();
            assertFalse(TenantContext.hasCurrentTenant());
        }
    }

    @Nested
    @DisplayName("getDefaultTenant")
    class GetDefaultTenant {

        @Test
        @DisplayName("获取默认租户应返回 'default'")
        void getDefaultTenant_shouldReturnDefaultValue() {
            assertEquals("default", TenantContext.getDefaultTenant());
        }
    }

    @Nested
    @DisplayName("Reactor Context 操作")
    class ReactorContextOperations {

        @Test
        @DisplayName("从 Reactor Context 获取租户ID - 正常流程")
        void getTenantFromContext_whenExists_shouldReturnValue() {
            Context ctx = Context.of(TenantContext.TENANT_CONTEXT_KEY, "tenant-001");
            assertEquals("tenant-001", TenantContext.getTenantFromContext(ctx));
        }

        @Test
        @DisplayName("从 Reactor Context 获取租户ID - 不存在时返回默认值")
        void getTenantFromContext_whenNotExists_shouldReturnDefault() {
            Context ctx = Context.empty();
            assertEquals(TenantContext.DEFAULT_TENANT, TenantContext.getTenantFromContext(ctx));
        }

        @Test
        @DisplayName("Reactor Context 键常量正确")
        void tenantContextKey_shouldBeCorrect() {
            assertEquals("woagent-tenant-id", TenantContext.TENANT_CONTEXT_KEY);
        }
    }

    @Nested
    @DisplayName("executeWithTenant 上下文执行")
    class ExecuteWithTenant {

        @Test
        @DisplayName("executeWithTenant - 在指定租户上下文中执行代码")
        void executeWithTenant_shouldRunInTenantContext() {
            final String[] capturedTenant = new String[1];

            TenantContext.executeWithTenant("tenant-001", () -> {
                capturedTenant[0] = TenantContext.getCurrentTenant();
            });

            assertEquals("tenant-001", capturedTenant[0]);
        }

        @Test
        @DisplayName("executeWithTenant - 执行完成后恢复原始上下文")
        void executeWithTenant_shouldRestoreOriginalContext() {
            TenantContext.setCurrentTenant("original-tenant");

            TenantContext.executeWithTenant("tenant-001", () -> {
                assertEquals("tenant-001", TenantContext.getCurrentTenant());
            });

            // 执行完成后应恢复原始上下文
            assertEquals("original-tenant", TenantContext.getCurrentTenant());
        }

        @Test
        @DisplayName("executeWithTenant - 原始上下文为空时执行完成后清理")
        void executeWithTenant_whenNoOriginalContext_shouldClear() {
            // 确保没有原始上下文
            TenantContext.clear();

            TenantContext.executeWithTenant("tenant-001", () -> {
                assertEquals("tenant-001", TenantContext.getCurrentTenant());
            });

            // 执行完成后应清理上下文
            assertFalse(TenantContext.hasCurrentTenant());
        }

        @Test
        @DisplayName("executeWithTenant - null 参数应抛出异常")
        void executeWithTenant_withNullTenantId_shouldThrowException() {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> TenantContext.executeWithTenant(null, () -> {})
            );
        }

        @Test
        @DisplayName("executeWithTenant - 空字符串参数应抛出异常")
        void executeWithTenant_withEmptyTenantId_shouldThrowException() {
            assertThrows(
                    IllegalArgumentException.class,
                    () -> TenantContext.executeWithTenant("", () -> {})
            );
        }

        @Test
        @DisplayName("executeWithTenant - action 抛出异常时仍应恢复上下文")
        void executeWithTenant_whenActionThrows_shouldStillRestoreContext() {
            TenantContext.setCurrentTenant("original-tenant");

            try {
                TenantContext.executeWithTenant("tenant-001", () -> {
                    throw new RuntimeException("测试异常");
                });
            } catch (RuntimeException e) {
                assertEquals("测试异常", e.getMessage());
            }

            // 即使 action 抛出异常，也应恢复原始上下文
            assertEquals("original-tenant", TenantContext.getCurrentTenant());
        }
    }

    @Nested
    @DisplayName("工具类保护")
    class UtilityClassProtection {

        @Test
        @DisplayName("私有构造函数应抛出异常")
        void privateConstructor_shouldThrowException() {
            assertThrows(UnsupportedOperationException.class, () -> {
                // 通过反射尝试实例化（验证构造函数保护）
                java.lang.reflect.Constructor<TenantContext> constructor =
                        TenantContext.class.getDeclaredConstructor();
                constructor.setAccessible(true);
                try {
                    constructor.newInstance();
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause();
                }
            });
        }
    }
}