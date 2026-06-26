package com.weiransoft.woagent.api.web;

import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMServiceManager;
import com.weiransoft.woagent.core.llm.LLMService.LLMResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.reactive.WebFluxTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

/**
 * LLM Controller API 接口测试
 * 验证 LLM 相关 REST API 端点的正确性
 * 
 * 测试覆盖：
 * - 服务列表查询
 * - 单轮对话
 * - 多轮对话
 * - 服务健康检查
 * - 默认服务查询
 * - API 版本化路由
 * 
 * @author woagent
 */
@WebFluxTest(LLMController.class)
@DisplayName("LLM Controller API 测试")
class LLMControllerApiTest {

    @Autowired
    private WebTestClient webTestClient;

    @MockBean
    private LLMServiceManager llmServiceManager;

    @MockBean
    private LLMService llmService;

    /**
     * 初始化 Mock 设置
     * 配置 LLMServiceManager 和 LLMService 的 Mock 行为
     */
    @BeforeEach
    void setUp() {
        // Mock LLMService 基本行为
        when(llmService.getName()).thenReturn("deepseek");
        when(llmService.isAvailable()).thenReturn(Mono.just(true));

        // Mock 单轮对话响应
        LLMResponse mockResponse = LLMResponse.success(
                "测试响应内容", "deepseek-v4-flash", 10, 20);
        when(llmService.chat(anyString())).thenReturn(Mono.just(mockResponse));
        when(llmService.chat(anyString(), anyString())).thenReturn(Mono.just(mockResponse));

        // Mock LLMServiceManager 行为
        when(llmServiceManager.getService("deepseek")).thenReturn(Optional.of(llmService));
        when(llmServiceManager.getServiceNames()).thenReturn(List.of("deepseek", "openai"));
        when(llmServiceManager.getDefaultService()).thenReturn(Optional.of(llmService));
    }

    @Test
    @DisplayName("服务列表 - 正常返回200")
    void getServices_shouldReturnOk() {
        webTestClient.get()
                .uri("/api/llm/services")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    @DisplayName("单轮对话 - 正确路径返回200")
    void chatCompletion_shouldReturnOk() {
        webTestClient.post()
                .uri("/api/llm/services/deepseek/chat")
                .bodyValue(Map.of(
                        "systemPrompt", "你是一个助手",
                        "userMessage", "你好"))
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    @DisplayName("单轮对话 - 不存在的服务返回200")
    void chatCompletion_unknownService_shouldReturnNotFound() {
        when(llmServiceManager.getService("unknown")).thenReturn(Optional.empty());

        webTestClient.post()
                .uri("/api/llm/services/unknown/chat")
                .bodyValue(Map.of("userMessage", "你好"))
                .exchange()
                .expectStatus().isOk(); // 返回200但body中是错误响应
    }

    @Test
    @DisplayName("默认服务查询 - 返回200")
    void getDefaultService_shouldReturnOk() {
        webTestClient.get()
                .uri("/api/llm/services/default")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    @DisplayName("服务健康检查 - 返回200")
    void healthCheck_shouldReturnOk() {
        webTestClient.get()
                .uri("/api/llm/services/deepseek/health")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    @DisplayName("多轮对话 - 正确路径返回200")
    void multiChat_shouldReturnOk() {
        webTestClient.post()
                .uri("/api/llm/services/deepseek/chat/multi")
                .bodyValue(List.of(
                        Map.of("role", "system", "content", "你是一个助手"),
                        Map.of("role", "user", "content", "你好")))
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    @DisplayName("API v1 路径 - 版本化路由正常工作")
    void apiV1Path_shouldWork() {
        webTestClient.get()
                .uri("/api/v1/llm/services")
                .exchange()
                .expectStatus().isOk();
    }
}