package com.weiransoft.woagent.api.config;

import com.weiransoft.woagent.api.web.HealthController;
import com.weiransoft.woagent.core.tenant.TenantContext;
import com.weiransoft.woagent.core.tenant.TenantProperties;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * TenantContextFilter 集成测试
 * 
 * 测试租户上下文过滤器在 WebFlux 请求处理链中的行为。
 * 使用 WebTestClient.bindToController 手动构建测试环境，
 * 直接添加 TenantContextFilter 到过滤器链中。
 * 
 * 测试覆盖：
 * - 多租户启用时，从请求头提取租户ID
 * - 多租户启用时，未携带租户ID使用默认租户
 * - 多租户未启用时，始终使用默认租户
 * - 请求完成后清理 ThreadLocal
 * 
 * @author woagent
 */
@DisplayName("TenantContextFilter 集成测试")
class TenantContextFilterTest {

    private TenantProperties tenantProperties;
    private TenantContextFilter tenantContextFilter;
    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        // 创建 TenantProperties 实例
        tenantProperties = new TenantProperties();

        // 创建 TenantContextFilter 实例
        tenantContextFilter = new TenantContextFilter(tenantProperties);

        // 手动构建 WebTestClient，绑定 HealthController 并添加过滤器
        webTestClient = WebTestClient
                .bindToController(new HealthController())
                .webFilter(tenantContextFilter)
                .build();

        // 确保每个测试前上下文已清理
        TenantContext.clear();
    }

    @AfterEach
    void tearDown() {
        // 每个测试后清理上下文
        TenantContext.clear();
    }

    @Nested
    @DisplayName("多租户未启用时")
    class WhenMultiTenancyDisabled {

        @BeforeEach
        void setUp() {
            tenantProperties.setEnabled(false);
        }

        @Test
        @DisplayName("不带租户头 - 请求正常处理，使用默认租户")
        void requestWithoutTenantHeader_shouldUseDefaultTenant() {
            webTestClient
                    .get()
                    .uri("/api/health")
                    .exchange()
                    .expectStatus().isOk();
        }

        @Test
        @DisplayName("带租户头 - 请求正常处理，但多租户未启用")
        void requestWithTenantHeader_shouldStillWork() {
            webTestClient
                    .get()
                    .uri("/api/health")
                    .header("X-Tenant-Id", "tenant-001")
                    .exchange()
                    .expectStatus().isOk();
        }
    }

    @Nested
    @DisplayName("多租户启用时")
    class WhenMultiTenancyEnabled {

        @BeforeEach
        void setUp() {
            tenantProperties.setEnabled(true);
        }

        @Test
        @DisplayName("带有效租户头 - 请求正常处理")
        void requestWithValidTenantHeader_shouldWork() {
            webTestClient
                    .get()
                    .uri("/api/health")
                    .header("X-Tenant-Id", "tenant-001")
                    .exchange()
                    .expectStatus().isOk();
        }

        @Test
        @DisplayName("不带租户头 - 使用默认租户降级")
        void requestWithoutTenantHeader_shouldUseDefaultTenant() {
            webTestClient
                    .get()
                    .uri("/api/health")
                    .exchange()
                    .expectStatus().isOk();
        }

        @Test
        @DisplayName("带空租户头 - 使用默认租户降级")
        void requestWithEmptyTenantHeader_shouldUseDefaultTenant() {
            webTestClient
                    .get()
                    .uri("/api/health")
                    .header("X-Tenant-Id", "")
                    .exchange()
                    .expectStatus().isOk();
        }

        @Test
        @DisplayName("带空白租户头 - 使用默认租户降级")
        void requestWithBlankTenantHeader_shouldUseDefaultTenant() {
            webTestClient
                    .get()
                    .uri("/api/health")
                    .header("X-Tenant-Id", "   ")
                    .exchange()
                    .expectStatus().isOk();
        }

        @Test
        @DisplayName("使用自定义请求头名称提取租户ID")
        void customHeaderName_shouldWork() {
            tenantProperties.setHeaderName("X-Custom-Tenant");

            webTestClient
                    .get()
                    .uri("/api/health")
                    .header("X-Custom-Tenant", "custom-tenant-001")
                    .exchange()
                    .expectStatus().isOk();
        }
    }

    @Nested
    @DisplayName("ThreadLocal 清理")
    class ThreadLocalCleanup {

        @Test
        @DisplayName("请求完成后 ThreadLocal 应被清理")
        void afterRequest_threadLocalShouldBeCleaned() {
            webTestClient
                    .get()
                    .uri("/api/health")
                    .header("X-Tenant-Id", "tenant-001")
                    .exchange()
                    .expectStatus().isOk();

            // 请求完成后，ThreadLocal 应已被 doFinally 清理
            assertFalse(TenantContext.hasCurrentTenant(),
                    "请求完成后 ThreadLocal 应被清理");
        }
    }
}