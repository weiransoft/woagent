package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.core.config.SystemConfigService;
import com.weiransoft.woagent.core.security.AuthenticationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.Map;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * 认证控制器 API 接口测试
 * 验证认证相关 REST API 端点的正确性
 * 
 * 测试覆盖：
 * - 用户登录（正常流程）
 * - 用户登录（异常流程：认证失败）
 * - 用户注册（正常流程）
 * - 用户注册（注册被禁用）
 * - 刷新 Token（正常流程）
 * - 刷新 Token（异常流程：Token 无效）
 * - 用户登出（正常流程）
 * 
 * @author woagent
 */
@WebFluxTest(AuthController.class)
@DisplayName("认证 Controller API 测试")
class AuthControllerApiTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private AuthenticationService authenticationService;

    @MockBean
    private SystemConfigService systemConfigService;

    /**
     * 初始化 Mock 设置
     * 配置 AuthenticationService 和 SystemConfigService 的 Mock 行为
     */
    @BeforeEach
    void setUp() {
        // 默认开启注册
        when(systemConfigService.isRegistrationEnabled()).thenReturn(true);
    }

    /**
     * 用户登录 - 正常流程返回200
     */
    @Test
    @DisplayName("用户登录 - 正确的用户名密码返回200")
    void login_shouldReturnOk() {
        Map<String, Object> loginResult = Map.of(
                "token", "test-token-123",
                "username", "admin",
                "role", "ADMIN"
        );
        when(authenticationService.login("admin", "password123")).thenReturn(loginResult);

        webTestClient.post()
                .uri("/api/auth/login")
                .bodyValue(Map.of(
                        "username", "admin",
                        "password", "password123"
                ))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 用户登录 - 异常流程：认证失败返回错误信息
     */
    @Test
    @DisplayName("用户登录 - 认证失败返回错误信息")
    void login_authFailed_shouldReturnError() {
        when(authenticationService.login("admin", "wrongpassword"))
                .thenThrow(new RuntimeException("用户名或密码错误"));

        webTestClient.post()
                .uri("/api/auth/login")
                .bodyValue(Map.of(
                        "username", "admin",
                        "password", "wrongpassword"
                ))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 用户注册 - 正常流程返回200
     */
    @Test
    @DisplayName("用户注册 - 正常注册返回200")
    void register_shouldReturnOk() {
        Map<String, Object> registerResult = Map.of(
                "username", "newuser",
                "role", "USER"
        );
        when(authenticationService.register("newuser", "password123", "新用户", "newuser@test.com"))
                .thenReturn(registerResult);

        webTestClient.post()
                .uri("/api/auth/register")
                .bodyValue(Map.of(
                        "username", "newuser",
                        "password", "password123",
                        "displayName", "新用户",
                        "email", "newuser@test.com"
                ))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 用户注册 - 注册被禁用时返回错误
     */
    @Test
    @DisplayName("用户注册 - 注册被禁用时返回错误")
    void register_disabled_shouldReturnError() {
        when(systemConfigService.isRegistrationEnabled()).thenReturn(false);

        webTestClient.post()
                .uri("/api/auth/register")
                .bodyValue(Map.of(
                        "username", "newuser",
                        "password", "password123"
                ))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 刷新 Token - 正常流程返回200
     */
    @Test
    @DisplayName("刷新 Token - 有效的 Token 返回200")
    void refreshToken_shouldReturnOk() {
        Map<String, Object> refreshResult = Map.of(
                "token", "new-token-456"
        );
        when(authenticationService.refreshToken("old-token-123")).thenReturn(refreshResult);

        webTestClient.post()
                .uri("/api/auth/refresh")
                .bodyValue(Map.of("token", "old-token-123"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 刷新 Token - 异常流程：Token 无效返回错误
     */
    @Test
    @DisplayName("刷新 Token - Token 无效返回错误")
    void refreshToken_invalidToken_shouldReturnError() {
        when(authenticationService.refreshToken("invalid-token"))
                .thenThrow(new RuntimeException("Token 无效或已过期"));

        webTestClient.post()
                .uri("/api/auth/refresh")
                .bodyValue(Map.of("token", "invalid-token"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("500");
    }

    /**
     * 用户登出 - 正常流程返回200
     */
    @Test
    @DisplayName("用户登出 - 正常登出返回200")
    void logout_shouldReturnOk() {
        webTestClient.post()
                .uri("/api/auth/logout")
                .bodyValue(Map.of("token", "test-token-123"))
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }
}