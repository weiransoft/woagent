package com.weiransoft.woagent.core.tenant;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TenantEntityListener 单元测试
 * 
 * 测试 JPA 实体监听器在实体持久化前自动注入租户ID的行为。
 * 
 * 测试覆盖：
 * - 实现了 TenantAware 接口的实体，未设置 tenantId 时自动注入
 * - 实现了 TenantAware 接口的实体，已设置 tenantId 时不覆盖
 * - 未实现 TenantAware 接口的实体，不做任何处理
 * - 不同租户上下文下的注入行为
 * 
 * @author woagent
 */
@DisplayName("TenantEntityListener 单元测试")
class TenantEntityListenerTest {

    private TenantEntityListener listener;

    @BeforeEach
    void setUp() {
        listener = new TenantEntityListener();
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        TenantContext.clear();
    }

    /**
     * 测试用的租户感知实体
     */
    private static class TestTenantEntity implements TenantAware {
        private String tenantId;

        @Override
        public String getTenantId() {
            return tenantId;
        }

        @Override
        public void setTenantId(String tenantId) {
            this.tenantId = tenantId;
        }
    }

    /**
     * 测试用的非租户感知实体
     */
    private static class NonTenantEntity {
        // 不实现 TenantAware 接口
    }

    @Nested
    @DisplayName("租户感知实体注入")
    class TenantAwareEntityInjection {

        @Test
        @DisplayName("实现了 TenantAware 且未设置 tenantId - 应自动注入当前租户")
        void prePersist_whenTenantAwareAndNotSet_shouldInjectTenantId() {
            TenantContext.setCurrentTenant("tenant-001");
            TestTenantEntity entity = new TestTenantEntity();

            assertNull(entity.getTenantId());

            listener.prePersist(entity);

            assertEquals("tenant-001", entity.getTenantId());
        }

        @Test
        @DisplayName("实现了 TenantAware 且已设置 tenantId - 不应覆盖已有值")
        void prePersist_whenTenantAwareAndAlreadySet_shouldNotOverride() {
            TenantContext.setCurrentTenant("tenant-001");
            TestTenantEntity entity = new TestTenantEntity();
            entity.setTenantId("tenant-002");

            listener.prePersist(entity);

            assertEquals("tenant-002", entity.getTenantId());
        }

        @Test
        @DisplayName("未设置租户上下文 - 应注入默认租户")
        void prePersist_whenNoTenantContext_shouldInjectDefaultTenant() {
            TestTenantEntity entity = new TestTenantEntity();

            listener.prePersist(entity);

            assertEquals(TenantContext.DEFAULT_TENANT, entity.getTenantId());
        }

        @Test
        @DisplayName("设置了空字符串 tenantId 的实体 - 应注入当前租户")
        void prePersist_whenTenantIdIsEmpty_shouldInjectTenantId() {
            TenantContext.setCurrentTenant("tenant-001");
            TestTenantEntity entity = new TestTenantEntity();
            entity.setTenantId("");

            listener.prePersist(entity);

            assertEquals("tenant-001", entity.getTenantId());
        }

        @Test
        @DisplayName("设置了空白字符串 tenantId 的实体 - 应注入当前租户")
        void prePersist_whenTenantIdIsBlank_shouldInjectTenantId() {
            TenantContext.setCurrentTenant("tenant-001");
            TestTenantEntity entity = new TestTenantEntity();
            entity.setTenantId("   ");

            listener.prePersist(entity);

            assertEquals("tenant-001", entity.getTenantId());
        }
    }

    @Nested
    @DisplayName("非租户感知实体")
    class NonTenantAwareEntity {

        @Test
        @DisplayName("未实现 TenantAware 的实体 - 不应抛出异常")
        void prePersist_whenNotTenantAware_shouldNotThrow() {
            NonTenantEntity entity = new NonTenantEntity();

            // 不应抛出异常
            assertDoesNotThrow(() -> listener.prePersist(entity));
        }

        @Test
        @DisplayName("null 实体 - 不应抛出异常")
        void prePersist_whenNullEntity_shouldNotThrow() {
            // 不应抛出异常（JPA 规范不会传递 null 给监听器，但防御性编程需要处理）
            assertDoesNotThrow(() -> listener.prePersist(null));
        }
    }

    @Nested
    @DisplayName("不同租户上下文")
    class DifferentTenantContexts {

        @Test
        @DisplayName("切换租户后应注入新租户ID")
        void prePersist_afterTenantSwitch_shouldInjectNewTenantId() {
            TestTenantEntity entity1 = new TestTenantEntity();
            TestTenantEntity entity2 = new TestTenantEntity();

            // 租户1
            TenantContext.setCurrentTenant("tenant-A");
            listener.prePersist(entity1);
            assertEquals("tenant-A", entity1.getTenantId());

            // 切换到租户2
            TenantContext.setCurrentTenant("tenant-B");
            listener.prePersist(entity2);
            assertEquals("tenant-B", entity2.getTenantId());
        }
    }
}