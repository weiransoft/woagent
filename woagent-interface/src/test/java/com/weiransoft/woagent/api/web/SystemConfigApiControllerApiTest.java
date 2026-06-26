package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.core.config.SystemConfigService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.util.HashMap;
import java.util.Map;

import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 系统配置控制器 API 接口测试
 * 验证系统配置相关 REST API 端点的正确性
 * 
 * 测试覆盖：
 * - 注册状态查询
 * - 系统配置查询
 * - 单个系统配置查询
 * - 系统配置更新
 * - 批量系统配置更新
 * - 默认配置查询
 * - 用户配置查询/更新
 * - 默认配置初始化
 * 
 * @author woagent
 */
@WebFluxTest(SystemConfigApiController.class)
@DisplayName("系统配置 Controller API 测试")
class SystemConfigApiControllerApiTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private SystemConfigService systemConfigService;

    /**
     * 初始化 Mock 设置
     * 配置 SystemConfigService 的 Mock 行为
     */
    @BeforeEach
    void setUp() {
        // 默认配置
        when(systemConfigService.isRegistrationEnabled()).thenReturn(true);
        when(systemConfigService.getConfig(anyString())).thenReturn("test-value");
        when(systemConfigService.getConfig(anyString(), anyString())).thenReturn("test-value");
        when(systemConfigService.setConfig(anyString(), anyString())).thenReturn(true);
        when(systemConfigService.setConfigs(anyMap(), anyString(), anyString())).thenReturn(true);
        when(systemConfigService.getDefaultUsername()).thenReturn("admin");
        when(systemConfigService.getDefaultRole()).thenReturn("ADMIN");
        when(systemConfigService.getDefaultDisplayName()).thenReturn("管理员");
    }

    /**
     * 获取注册状态 - 正常返回200
     */
    @Test
    @DisplayName("获取注册状态 - 正常返回200")
    void getRegistrationStatus_shouldReturnOk() {
        webTestClient.get()
                .uri("/api/config/registration/status")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取系统配置 - 正常返回200
     */
    @Test
    @DisplayName("获取系统配置 - 正常返回200")
    void getSystemConfigs_shouldReturnOk() {
        Map<String, String> configs = new HashMap<>();
        configs.put("app.name", "WoAgent");
        when(systemConfigService.getAllSystemConfigs()).thenReturn(configs);

        webTestClient.get()
                .uri("/api/config/system")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取单个系统配置 - 正常返回200
     */
    @Test
    @DisplayName("获取单个系统配置 - 正常返回200")
    void getSystemConfig_shouldReturnOk() {
        webTestClient.get()
                .uri("/api/config/system/app.name")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 更新系统配置 - 正常返回200
     */
    @Test
    @DisplayName("更新系统配置 - 正常更新返回200")
    void updateSystemConfig_shouldReturnOk() {
        Map<String, String> request = Map.of(
                "key", "app.name",
                "value", "WoAgent-Updated"
        );

        webTestClient.put()
                .uri("/api/config/system")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 批量更新系统配置 - 正常返回200
     */
    @Test
    @DisplayName("批量更新系统配置 - 正常更新返回200")
    void batchUpdateSystemConfigs_shouldReturnOk() {
        Map<String, String> configs = Map.of(
                "app.name", "WoAgent",
                "app.version", "2.0.0"
        );

        webTestClient.put()
                .uri("/api/config/system/batch")
                .bodyValue(configs)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取默认配置 - 正常返回200
     */
    @Test
    @DisplayName("获取默认配置 - 正常返回200")
    void getDefaultConfigs_shouldReturnOk() {
        webTestClient.get()
                .uri("/api/config/defaults")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取用户配置 - 正常返回200
     */
    @Test
    @DisplayName("获取用户配置 - 正常返回200")
    void getUserConfigs_shouldReturnOk() {
        Map<String, String> userConfigs = new HashMap<>();
        userConfigs.put("theme", "dark");
        when(systemConfigService.getAllUserConfigs("user-001")).thenReturn(userConfigs);

        webTestClient.get()
                .uri("/api/config/user/user-001")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 更新用户配置 - 正常返回200
     */
    @Test
    @DisplayName("更新用户配置 - 正常更新返回200")
    void updateUserConfig_shouldReturnOk() {
        when(systemConfigService.setUserConfig(eq("theme"), eq("light"), eq("user-001")))
                .thenReturn(true);

        Map<String, String> request = Map.of(
                "key", "theme",
                "value", "light"
        );

        webTestClient.put()
                .uri("/api/config/user/user-001")
                .bodyValue(request)
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 获取单个用户配置 - 正常返回200
     */
    @Test
    @DisplayName("获取单个用户配置 - 正常返回200")
    void getUserConfig_shouldReturnOk() {
        when(systemConfigService.getUserConfig("theme", "user-001")).thenReturn("dark");

        webTestClient.get()
                .uri("/api/config/user/user-001/theme")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }

    /**
     * 初始化默认配置 - 正常返回200
     */
    @Test
    @DisplayName("初始化默认配置 - 正常返回200")
    void initializeDefaultConfigs_shouldReturnOk() {
        webTestClient.post()
                .uri("/api/config/initialize")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.code").isEqualTo("200");
    }
}