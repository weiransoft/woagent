package com.weiransoft.woagent.api.web;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.security.reactive.ReactiveSecurityAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * 健康检查控制器 API 接口测试
 * 验证健康检查 REST API 端点的正确性
 * 
 * 通过 excludeAutoConfiguration 排除安全自动配置，避免认证问题
 * 
 * 测试覆盖：
 * - 健康检查正常返回
 * - 响应体包含状态和消息
 * 
 * @author woagent
 */
@WebFluxTest(value = HealthController.class, excludeAutoConfiguration = {ReactiveSecurityAutoConfiguration.class})
@DisplayName("健康检查 Controller API 测试")
class HealthControllerApiTest {

    @Autowired
    private WebTestClient webTestClient;

    /**
     * 健康检查 - 正常返回200且包含UP状态
     */
    @Test
    @DisplayName("健康检查 - 正常返回200且状态为UP")
    void health_shouldReturnUpStatus() {
        webTestClient
                .get()
                .uri("/api/health")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200")
                .jsonPath("$.data.status").isEqualTo("UP")
                .jsonPath("$.data.message").isEqualTo("WoAgent is running");
    }
}