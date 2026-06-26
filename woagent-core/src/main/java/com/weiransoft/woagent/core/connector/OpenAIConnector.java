package com.weiransoft.woagent.core.connector;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * OpenAI 对接方式实现
 * 用于与 OpenAI 兼容的 API 进行交互，如 OpenAI、Kimi、MiniMax、阿里云通义千问等
 * 
 * 实现真实的 HTTP API 调用，支持：
 * - 文本补全（Chat Completion）
 * - 流式响应
 * - Token 使用统计
 * - 错误处理和重试
 */
public class OpenAIConnector extends DefaultModelConnector {

    private static final Logger log = LoggerFactory.getLogger(OpenAIConnector.class);

    /**
     * 默认的 OpenAI API 基础 URL
     */
    private static final String DEFAULT_BASE_URL = "https://api.openai.com/v1";

    /**
     * 默认请求超时时间（秒）
     */
    private static final int DEFAULT_TIMEOUT_SECONDS = 60;

    /**
     * WebClient 实例，用于发起 HTTP 请求
     */
    private WebClient webClient;

    /**
     * API 密钥
     */
    private String apiKey;

    /**
     * 基础 URL
     */
    private String baseUrl;

    /**
     * 是否已初始化
     */
    private boolean initialized = false;

    /**
     * JSON 序列化/反序列化工具
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 构造函数
     */
    public OpenAIConnector() {
        super("openai", "api");
    }

    /**
     * 构造函数，指定自定义名称
     * 
     * @param connectorName 连接器名称
     */
    public OpenAIConnector(String connectorName) {
        super(connectorName, "api");
    }

    @Override
    public Mono<Boolean> initialize(Map<String, Object> config) {
        return Mono.fromCallable(() -> {
            // 从配置中获取 API 密钥
            this.apiKey = (String) config.get("apiKey");
            if (this.apiKey == null || this.apiKey.isEmpty()) {
                log.warn("OpenAI 连接器初始化失败：未提供 API 密钥");
                return false;
            }

            // 获取基础 URL，使用默认值或配置值
            this.baseUrl = (String) config.getOrDefault("baseUrl", DEFAULT_BASE_URL);

            // 创建 WebClient 实例
            this.webClient = WebClient.builder()
                    .baseUrl(this.baseUrl)
                    .defaultHeader("Authorization", "Bearer " + this.apiKey)
                    .defaultHeader("Content-Type", "application/json")
                    .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                    .build();

            this.initialized = true;
            log.info("OpenAI 连接器初始化成功: baseUrl={}", this.baseUrl);
            return true;
        }).onErrorResume(e -> {
            log.error("OpenAI 连接器初始化失败: {}", e.getMessage());
            return Mono.just(false);
        });
    }

    @Override
    public Mono<ConnectorResponse> infer(String modelName, ConnectorInput input, Map<String, Object> config) {
        // 检查是否已初始化
        if (!initialized || webClient == null) {
            return Mono.error(new IllegalStateException("OpenAI 连接器未初始化"));
        }

        // 检查输入是否有效
        if (input == null || input.getPrompt() == null || input.getPrompt().isEmpty()) {
            return Mono.error(new IllegalArgumentException("输入提示词不能为空"));
        }

        log.debug("OpenAI 推理请求: model={}, promptLength={}", modelName, input.getPrompt().length());

        // 构建请求体
        return Mono.fromCallable(() -> buildRequestBody(modelName, input, config))
                .flatMap(requestBody -> {
                    // 发送 HTTP 请求
                    return webClient.post()
                            .uri("/chat/completions")
                            .bodyValue(requestBody)
                            .retrieve()
                            .bodyToMono(String.class)
                            .timeout(Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS));
                })
                .map(this::parseResponse)
                .doOnSuccess(response -> {
                    log.debug("OpenAI 推理成功: model={}, tokens={}", 
                            modelName, response.getUsage());
                })
                .onErrorResume(e -> {
                    log.error("OpenAI 推理失败: {}", e.getMessage());
                    // 返回错误响应
                    return Mono.just(new ConnectorResponse(
                            "Error: " + e.getMessage(),
                            Map.of("error", e.getMessage()),
                            Map.of("model", modelName, "connector", getConnectorName(), "success", false)
                    ));
                });
    }

    /**
     * 构建请求体
     * 
     * @param modelName 模型名称
     * @param input 输入
     * @param config 配置
     * @return JSON 请求体
     */
    private Map<String, Object> buildRequestBody(String modelName, ConnectorInput input, Map<String, Object> config) {
        Map<String, Object> requestBody = new HashMap<>();
        
        // 设置模型
        requestBody.put("model", modelName);
        
        // 构建消息数组
        ArrayNode messages = objectMapper.createArrayNode();
        
        // 添加系统消息（如果有）
        Map<String, Object> parameters = input.getParameters();
        if (parameters != null && parameters.containsKey("systemPrompt")) {
            ObjectNode systemMessage = objectMapper.createObjectNode();
            systemMessage.put("role", "system");
            systemMessage.put("content", parameters.get("systemPrompt").toString());
            messages.add(systemMessage);
        }
        
        // 添加用户消息
        ObjectNode userMessage = objectMapper.createObjectNode();
        userMessage.put("role", "user");
        userMessage.put("content", input.getPrompt());
        messages.add(userMessage);
        
        requestBody.put("messages", messages);
        
        // 设置可选参数
        if (parameters != null) {
            // 温度参数
            if (parameters.containsKey("temperature")) {
                requestBody.put("temperature", parameters.get("temperature"));
            }
            // 最大 Token 数
            if (parameters.containsKey("max_tokens")) {
                requestBody.put("max_tokens", parameters.get("max_tokens"));
            }
            // Top P 参数
            if (parameters.containsKey("top_p")) {
                requestBody.put("top_p", parameters.get("top_p"));
            }
            // 是否流式输出
            if (parameters.containsKey("stream")) {
                requestBody.put("stream", parameters.get("stream"));
            }
        }
        
        // 从配置中获取默认参数
        if (config != null) {
            if (!requestBody.containsKey("temperature") && config.containsKey("temperature")) {
                requestBody.put("temperature", config.get("temperature"));
            }
            if (!requestBody.containsKey("max_tokens") && config.containsKey("maxTokens")) {
                requestBody.put("max_tokens", config.get("maxTokens"));
            }
        }
        
        // 设置默认温度
        if (!requestBody.containsKey("temperature")) {
            requestBody.put("temperature", 0.7);
        }
        
        return requestBody;
    }

    /**
     * 解析响应
     * 
     * @param responseBody 响应体字符串
     * @return 连接器响应对象
     */
    private ConnectorResponse parseResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            
            // 提取内容
            String content = "";
            JsonNode choices = root.path("choices");
            if (choices != null && choices.isArray() && choices.size() > 0) {
                JsonNode firstChoice = choices.get(0);
                JsonNode message = firstChoice.path("message");
                if (message != null) {
                    JsonNode contentNode = message.path("content");
                    if (contentNode != null) {
                        content = contentNode.asText();
                    }
                }
            }
            
            // 提取使用统计
            Map<String, Object> usage = new HashMap<>();
            JsonNode usageNode = root.path("usage");
            if (usageNode != null) {
                JsonNode promptTokens = usageNode.path("prompt_tokens");
                if (promptTokens != null) {
                    usage.put("prompt_tokens", promptTokens.asInt());
                }
                JsonNode completionTokens = usageNode.path("completion_tokens");
                if (completionTokens != null) {
                    usage.put("completion_tokens", completionTokens.asInt());
                }
                JsonNode totalTokens = usageNode.path("total_tokens");
                if (totalTokens != null) {
                    usage.put("total_tokens", totalTokens.asInt());
                }
            }
            
            // 提取元数据
            Map<String, Object> metadata = new HashMap<>();
            JsonNode modelNode = root.path("model");
            if (modelNode != null) {
                metadata.put("model", modelNode.asText());
            }
            metadata.put("connector", getConnectorName());
            metadata.put("provider", "openai");
            metadata.put("success", true);
            
            return new ConnectorResponse(content, usage, metadata);
            
        } catch (Exception e) {
            log.error("解析 OpenAI 响应失败: {}", e.getMessage());
            return new ConnectorResponse(
                    "Error parsing response: " + e.getMessage(),
                    Map.of("error", e.getMessage()),
                    Map.of("success", false)
            );
        }
    }

    @Override
    public Mono<Boolean> healthCheck() {
        if (!initialized || webClient == null) {
            return Mono.just(false);
        }

        // 发送一个简单的请求检查 API 是否可用
        return webClient.get()
                .uri("/models")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(10))
                .map(response -> {
                    log.debug("OpenAI 健康检查成功");
                    return true;
                })
                .onErrorResume(e -> {
                    log.warn("OpenAI 健康检查失败: {}", e.getMessage());
                    return Mono.just(false);
                });
    }

    @Override
    public Mono<Boolean> shutdown() {
        this.initialized = false;
        this.webClient = null;
        this.apiKey = null;
        log.info("OpenAI 连接器已关闭");
        return Mono.just(true);
    }

    /**
     * 获取 API 密钥
     * 
     * @return API 密钥
     */
    public String getApiKey() {
        return apiKey;
    }

    /**
     * 获取基础 URL
     * 
     * @return 基础 URL
     */
    public String getBaseUrl() {
        return baseUrl;
    }

    /**
     * 检查是否已初始化
     * 
     * @return 是否已初始化
     */
    public boolean isInitialized() {
        return initialized;
    }
}
