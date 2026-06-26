package com.weiransoft.woagent.core.connector;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.util.Map;

/**
 * VLLM 对接方式实现
 * 用于与本地 vLLM 模型进行交互
 */
public class VLLMConnector extends DefaultModelConnector {

    private static final Logger log = LoggerFactory.getLogger(VLLMConnector.class);

    private WebClient webClient;
    private String baseUrl;
    private boolean initialized = false;

    /**
     * 构造函数
     */
    public VLLMConnector() {
        super("vllm", "local");
    }

    @Override
    public Mono<Boolean> initialize(Map<String, Object> config) {
        // 初始化 VLLM 对接方式
        // 从配置中获取基础 URL，默认为 http://localhost:8000
        this.baseUrl = (String) config.getOrDefault("baseUrl", "http://localhost:8000");
        
        // 初始化 WebClient
        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .build();
        
        this.initialized = true;
        log.info("VLLM 连接器初始化成功：baseUrl={}", this.baseUrl);
        return super.initialize(config);
    }

    @Override
    public Mono<ConnectorResponse> infer(String modelName, ConnectorInput input, Map<String, Object> config) {
        // 执行 VLLM 模型调用
        // 构建 VLLM API 请求体
        Map<String, Object> requestBody = Map.of(
                "model", modelName,
                "prompt", input.getPrompt(),
                "max_tokens", config.getOrDefault("max_tokens", 100),
                "temperature", config.getOrDefault("temperature", 0.7),
                "top_p", config.getOrDefault("top_p", 0.95)
        );
        
        // 调用 VLLM API 的 /v1/completions 端点
        return webClient.post()
                .uri("/v1/completions")
                .header("Content-Type", "application/json")
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(Map.class)
                .map(response -> {
                    // 解析 VLLM API 响应
                    String text = "";
                    Map<?, ?> choices = (Map<?, ?>) ((java.util.List<?>) response.get("choices")).get(0);
                    if (choices.containsKey("text")) {
                        text = (String) choices.get("text");
                    }
                    
                    // 解析 token 使用情况
                    Map<String, Object> usage = new java.util.HashMap<>();
                    if (response.containsKey("usage")) {
                        Map<?, ?> usageMap = (Map<?, ?>) response.get("usage");
                        usage.put("prompt_tokens", usageMap.get("prompt_tokens"));
                        usage.put("completion_tokens", usageMap.get("completion_tokens"));
                        usage.put("total_tokens", usageMap.get("total_tokens"));
                    } else {
                        // 如果没有 usage 信息，使用默认值
                        usage.put("prompt_tokens", 0);
                        usage.put("completion_tokens", 0);
                        usage.put("total_tokens", 0);
                    }
                    
                    // 构建 ConnectorResponse
                    return new ConnectorResponse(
                            text,
                            usage,
                            Map.of("model", modelName, "connector", getConnectorName(), "provider", "vllm")
                    );
                })
                .onErrorResume(error -> {
                    log.error("VLLM API 调用失败: model={}, baseUrl={}, error={}", 
                        modelName, baseUrl, error.getMessage(), error);
                    
                    return Mono.just(new ConnectorResponse(
                            "Error: " + error.getMessage(),
                            Map.of("prompt_tokens", 0, "completion_tokens", 0, "total_tokens", 0),
                            Map.of("model", modelName, "connector", getConnectorName(), "provider", "vllm", "error", error.getMessage())
                    ));
                });
    }

    @Override
    public Mono<Boolean> healthCheck() {
        if (!initialized || webClient == null) {
            return Mono.just(false);
        }
        
        // 检查 VLLM 对接方式健康状态
        // 调用 VLLM API 的 /health 端点（返回纯文本 "ok"）
        return webClient.get()
                .uri("/health")
                .retrieve()
                .bodyToMono(String.class)
                .map(response -> {
                    // vLLM 的 health 端点返回纯文本 "ok"
                    boolean isHealthy = "ok".equals(response.trim());
                    if (isHealthy) {
                        log.debug("VLLM 健康检查成功");
                    } else {
                        log.warn("VLLM 健康检查返回异常响应：{}", response);
                    }
                    return isHealthy;
                })
                .onErrorResume(error -> {
                    // 处理错误情况
                    log.warn("VLLM 健康检查失败：{}", error.getMessage());
                    return Mono.just(false);
                });
    }
}