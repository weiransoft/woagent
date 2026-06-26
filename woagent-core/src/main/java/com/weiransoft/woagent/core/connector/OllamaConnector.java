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
import java.util.Map;

/**
 * Ollama 对接方式实现
 * 用于与本地 Ollama 模型进行交互
 * 
 * Ollama API 文档：https://github.com/ollama/ollama/blob/main/docs/api.md
 * 支持的原生 API 端点：
 * - POST /api/chat - 聊天完成（支持工具调用）
 * - POST /api/generate - 文本生成
 * - GET /api/tags - 获取模型列表
 * - POST /api/show - 显示模型信息
 */
public class OllamaConnector extends DefaultModelConnector {

    private static final Logger log = LoggerFactory.getLogger(OllamaConnector.class);

    /**
     * 默认的 Ollama API 基础 URL
     */
    private static final String DEFAULT_BASE_URL = "http://localhost:11434";

    /**
     * 默认请求超时时间（秒）
     */
    private static final int DEFAULT_TIMEOUT_SECONDS = 120;

    /**
     * WebClient 实例，用于发起 HTTP 请求
     */
    private WebClient webClient;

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
    public OllamaConnector() {
        super("ollama", "local");
    }

    @Override
    public Mono<Boolean> initialize(Map<String, Object> config) {
        return Mono.fromCallable(() -> {
            // 获取基础 URL，使用默认值或配置值
            this.baseUrl = (String) config.getOrDefault("baseUrl", DEFAULT_BASE_URL);

            // 创建 WebClient 实例
            this.webClient = WebClient.builder()
                    .baseUrl(this.baseUrl)
                    .defaultHeader("Content-Type", "application/json")
                    .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(16 * 1024 * 1024))
                    .build();

            this.initialized = true;
            log.info("Ollama 连接器初始化成功：baseUrl={}", this.baseUrl);
            return true;
        }).onErrorResume(e -> {
            log.error("Ollama 连接器初始化失败：{}", e.getMessage());
            return Mono.just(false);
        });
    }

    @Override
    public Mono<ConnectorResponse> infer(String modelName, ConnectorInput input, Map<String, Object> config) {
        // 检查是否已初始化
        if (!initialized || webClient == null) {
            return Mono.error(new IllegalStateException("Ollama 连接器未初始化"));
        }

        // 检查输入是否有效
        if (input == null || input.getPrompt() == null || input.getPrompt().isEmpty()) {
            return Mono.error(new IllegalArgumentException("输入提示词不能为空"));
        }

        log.debug("Ollama 推理请求：model={}, promptLength={}", modelName, input.getPrompt().length());

        // 构建请求体
        return Mono.fromCallable(() -> buildChatRequestBody(modelName, input, config))
                .flatMap(requestBody -> {
                    // 发送 HTTP 请求到 Ollama 原生 API /api/chat 端点
                    return webClient.post()
                            .uri("/api/chat")
                            .bodyValue(requestBody)
                            .retrieve()
                            .bodyToMono(String.class)
                            .timeout(Duration.ofSeconds(DEFAULT_TIMEOUT_SECONDS));
                })
                .map(this::parseChatResponse)
                .doOnSuccess(response -> {
                    log.debug("Ollama 推理成功：model={}, tokens={}", 
                            modelName, response.getUsage());
                })
                .onErrorResume(e -> {
                    log.error("Ollama 推理失败：{}", e.getMessage());
                    // 返回错误响应
                    return Mono.just(new ConnectorResponse(
                            "Error: " + e.getMessage(),
                            Map.of("error", e.getMessage()),
                            Map.of("model", modelName, "connector", getConnectorName(), "success", false)
                    ));
                });
    }

    /**
     * 构建聊天请求体（使用 Ollama 原生 /api/chat 格式）
     * 
     * @param modelName 模型名称
     * @param input 输入
     * @param config 配置
     * @return JSON 请求体
     */
    private Map<String, Object> buildChatRequestBody(String modelName, ConnectorInput input, Map<String, Object> config) {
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
                requestBody.put("options", Map.of("temperature", parameters.get("temperature")));
            }
            // 最大 Token 数
            if (parameters.containsKey("max_tokens")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> options = (Map<String, Object>) requestBody.get("options");
                if (options == null) {
                    options = new HashMap<>();
                    requestBody.put("options", options);
                }
                options.put("num_predict", parameters.get("max_tokens"));
            }
            // Top P 参数
            if (parameters.containsKey("top_p")) {
                @SuppressWarnings("unchecked")
                Map<String, Object> options = (Map<String, Object>) requestBody.get("options");
                if (options == null) {
                    options = new HashMap<>();
                    requestBody.put("options", options);
                }
                options.put("top_p", parameters.get("top_p"));
            }
        }
        
        // 从配置中获取默认参数
        if (config != null) {
            if (!requestBody.containsKey("options")) {
                requestBody.put("options", new HashMap<>());
            }
            @SuppressWarnings("unchecked")
            Map<String, Object> options = (Map<String, Object>) requestBody.get("options");
            
            if (!options.containsKey("temperature") && config.containsKey("temperature")) {
                options.put("temperature", config.get("temperature"));
            }
            if (!options.containsKey("num_predict") && config.containsKey("maxTokens")) {
                options.put("num_predict", config.get("maxTokens"));
            }
        }
        
        // 设置流式输出为 false（同步等待响应）
        requestBody.put("stream", false);
        
        return requestBody;
    }

    /**
     * 解析聊天响应
     * 
     * @param responseBody 响应体字符串
     * @return 连接器响应对象
     */
    private ConnectorResponse parseChatResponse(String responseBody) {
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            
            // 提取内容
            String content = "";
            JsonNode messageNode = root.path("message");
            if (messageNode != null && !messageNode.isMissingNode()) {
                JsonNode contentNode = messageNode.path("content");
                if (contentNode != null && !contentNode.isMissingNode()) {
                    content = contentNode.asText();
                }
            }
            
            // 提取使用统计
            Map<String, Object> usage = new HashMap<>();
            JsonNode promptEvalCount = root.path("prompt_eval_count");
            if (promptEvalCount != null && !promptEvalCount.isMissingNode()) {
                usage.put("prompt_tokens", promptEvalCount.asInt());
            }
            JsonNode evalCount = root.path("eval_count");
            if (evalCount != null && !evalCount.isMissingNode()) {
                usage.put("completion_tokens", evalCount.asInt());
            }
            // 计算总 token 数
            int promptTokens = (int) usage.getOrDefault("prompt_tokens", 0);
            int completionTokens = (int) usage.getOrDefault("completion_tokens", 0);
            usage.put("total_tokens", promptTokens + completionTokens);
            
            // 提取元数据
            Map<String, Object> metadata = new HashMap<>();
            JsonNode modelNode = root.path("model");
            if (modelNode != null && !modelNode.isMissingNode()) {
                metadata.put("model", modelNode.asText());
            } else {
                metadata.put("model", "unknown");
            }
            metadata.put("connector", getConnectorName());
            metadata.put("provider", "ollama");
            metadata.put("success", true);
            metadata.put("done", root.path("done").asBoolean(false));
            
            return new ConnectorResponse(content, usage, metadata);
            
        } catch (Exception e) {
            log.error("解析 Ollama 响应失败：{}", e.getMessage());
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

        // 发送一个简单的请求到 /api/tags 端点检查 API 是否可用
        return webClient.get()
                .uri("/api/tags")
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(10))
                .map(response -> {
                    log.debug("Ollama 健康检查成功");
                    return true;
                })
                .onErrorResume(e -> {
                    log.warn("Ollama 健康检查失败：{}", e.getMessage());
                    return Mono.just(false);
                });
    }

    @Override
    public Mono<Boolean> shutdown() {
        this.initialized = false;
        this.webClient = null;
        this.baseUrl = null;
        log.info("Ollama 连接器已关闭");
        return Mono.just(true);
    }

    /**
     * 获取基础 URL
     * 
     * @return 基础 URL
     */
    public String getBaseUrl() {
        return baseUrl;
    }
}
