package com.weiransoft.woagent.core.tenant;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TenantProperties 单元测试
 * 
 * 测试多租户配置属性类的默认值、getter/setter 方法和 toString 方法。
 * 
 * 测试覆盖：
 * - 默认值验证
 * - 各属性的 getter/setter
 * - toString 完整性
 * 
 * @author woagent
 */
@DisplayName("TenantProperties 单元测试")
class TenantPropertiesTest {

    @Nested
    @DisplayName("默认值测试")
    class DefaultValues {

        @Test
        @DisplayName("默认启用状态应为 false")
        void defaultEnabled_shouldBeFalse() {
            TenantProperties properties = new TenantProperties();
            assertFalse(properties.isEnabled());
        }

        @Test
        @DisplayName("默认请求头名称应为 X-Tenant-Id")
        void defaultHeaderName_shouldBeCorrect() {
            TenantProperties properties = new TenantProperties();
            assertEquals("X-Tenant-Id", properties.getHeaderName());
        }

        @Test
        @DisplayName("默认租户ID应为 default")
        void defaultTenant_shouldBeCorrect() {
            TenantProperties properties = new TenantProperties();
            assertEquals("default", properties.getDefaultTenant());
        }
    }

    @Nested
    @DisplayName("Setter/Getter 测试")
    class SetterGetter {

        @Test
        @DisplayName("设置 enabled 为 true 后 getter 应返回 true")
        void setEnabled_shouldWork() {
            TenantProperties properties = new TenantProperties();
            properties.setEnabled(true);
            assertTrue(properties.isEnabled());
        }

        @Test
        @DisplayName("设置 headerName 后 getter 应返回设置的值")
        void setHeaderName_shouldWork() {
            TenantProperties properties = new TenantProperties();
            properties.setHeaderName("X-Custom-Tenant");
            assertEquals("X-Custom-Tenant", properties.getHeaderName());
        }

        @Test
        @DisplayName("设置 defaultTenant 后 getter 应返回设置的值")
        void setDefaultTenant_shouldWork() {
            TenantProperties properties = new TenantProperties();
            properties.setDefaultTenant("my-tenant");
            assertEquals("my-tenant", properties.getDefaultTenant());
        }

        @Test
        @DisplayName("设置完整配置后所有属性应正确返回")
        void setAllProperties_shouldWork() {
            TenantProperties properties = new TenantProperties();
            properties.setEnabled(true);
            properties.setHeaderName("X-Org-Id");
            properties.setDefaultTenant("org-default");

            assertTrue(properties.isEnabled());
            assertEquals("X-Org-Id", properties.getHeaderName());
            assertEquals("org-default", properties.getDefaultTenant());
        }
    }

    @Nested
    @DisplayName("toString 测试")
    class ToString {

        @Test
        @DisplayName("toString 应包含所有配置属性")
        void toString_shouldContainAllProperties() {
            TenantProperties properties = new TenantProperties();
            properties.setEnabled(true);
            properties.setHeaderName("X-Tenant-Id");
            properties.setDefaultTenant("default");

            String str = properties.toString();
            assertTrue(str.contains("enabled=true"));
            assertTrue(str.contains("headerName='X-Tenant-Id'"));
            assertTrue(str.contains("defaultTenant='default'"));
        }
    }
}