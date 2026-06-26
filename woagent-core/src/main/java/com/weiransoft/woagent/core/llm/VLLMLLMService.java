package com.weiransoft.woagent.core.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import io.netty.resolver.DefaultAddressResolverGroup;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.model.function.FunctionCallback;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * VLLM LLM 服务实现
 * 
 * VLLM 提供 OpenAI 兼容的 API 接口，支持：
 * - /v1/chat/completions 端点（对话补全）
 * - /v1/completions 端点（文本补全）
 * - /v1/models 端点（模型列表）
 * - 流式输出（SSE）
 * 
 * 配置参数：
 *   baseUrl: http://localhost:8000（默认）
 *   model: 部署的模型名称
 *   contextSize: 根据模型配置
 * 
 * @author woagent
 * @since 2026-06-12
 */
public class VLLMLLMService implements LLMService {

    private static final Logger log = LoggerFactory.getLogger(VLLMLLMService.class);

    /** VLLM API 默认基础地址 */
    private static final String DEFAULT_BASE_URL = "http://localhost:8000";

    /** VLLM 对话端点路径（OpenAI 兼容格式） */
    private static final String CHAT_COMPLETIONS_PATH = "/v1/chat/completions";

    /** VLLM 模型列表端点路径 */
    private static final String MODELS_PATH = "/v1/models";

    /** VLLM 健康检查端点路径 */
    private static final String HEALTH_PATH = "/health";

    /** 默认模型名称 */
    private static final String DEFAULT_MODEL = "default";

    /** 默认请求超时时间 */
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(180);

    /** API 基础地址 */
    private final String baseUrl;

    /** 当前使用的模型名称（使用 volatile 保证线程安全） */
    private volatile String currentModel;

    /** 异步 HTTP 客户端（用于所有 API 调用） */
    private final WebClient webClient;

    /** JSON 对象映射器 */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 已注册的函数回调 */
    private final List<FunctionCallback> registeredFunctions = new ArrayList<>();

    /** 模型信息缓存 */
    private final Map<String, ModelInfo> modelInfoCache = new ConcurrentHashMap<>();

    /**
     * 构造 VLLM LLM 服务
     * 
     * @param baseUrl VLLM 服务基础地址
     * @param model 默认模型名称
     */
    public VLLMLLMService(String baseUrl, String model) {
        this.baseUrl = (baseUrl != null && !baseUrl.isEmpty()) ? baseUrl : DEFAULT_BASE_URL;
        this.currentModel = (model != null && !model.isEmpty()) ? model : DEFAULT_MODEL;

        // 初始化 WebClient，使用 JVM DNS 解析器避免 Netty DNS 兼容问题
        this.webClient = WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(
                        HttpClient.create().resolver(DefaultAddressResolverGroup.INSTANCE)))
                .baseUrl(this.baseUrl)
                .defaultHeader("Content-Type", "application/json")
                .build();

        initModelInfoCache();
        log.info("VLLM LLM 服务初始化完成, baseUrl={}, model={}", this.baseUrl, this.currentModel);
    }

    /**
     * 构造 VLLM LLM 服务（使用默认地址）
     * 
     * @param model 默认模型名称
     */
    public VLLMLLMService(String model) {
        this(DEFAULT_BASE_URL, model);
    }

    /**
     * 测试用构造函数
     * 
     * @param webClient 预配置的 WebClient
     * @param model 模型名称
     */
    public VLLMLLMService(WebClient webClient, String model) {
        this.baseUrl = DEFAULT_BASE_URL;
        this.currentModel = model;
        this.webClient = webClient;
        initModelInfoCache();
    }

    /**
     * 初始化模型信息缓存
     * VLLM 支持任意模型，这里只缓存常见模型的基本信息
     */
    private void initModelInfoCache() {
        // VLLM 通常部署本地模型，成本为 0
        modelInfoCache.put("default", new ModelInfo("default", "VLLM", 32000, true, false, false, 0, 0));
        modelInfoCache.put("llama-3", new ModelInfo("llama-3", "VLLM", 8192, true, false, false, 0, 0));
        modelInfoCache.put("llama-3.1-8b", new ModelInfo("llama-3.1-8b", "VLLM", 128000, true, false, false, 0, 0));
        modelInfoCache.put("llama-3.1-70b", new ModelInfo("llama-3.1-70b", "VLLM", 128000, true, false, false, 0, 0));
        modelInfoCache.put("qwen2.5-7b", new ModelInfo("qwen2.5-7b", "VLLM", 32000, true, false, false, 0, 0));
        modelInfoCache.put("qwen2.5-72b", new ModelInfo("qwen2.5-72b", "VLLM", 128000, true, false, false, 0, 0));
    }

    @Override
    public String getName() {
        return "VLLM";
    }

    @Override
    public LLMServiceType getType() {
        // VLLM 使用 CUSTOM 类型，因为它不是标准的 OpenAI/DeepSeek 等
        return LLMServiceType.CUSTOM;
    }

    @Override
    public Mono<Boolean> isAvailable() {
        return webClient.get()
                .uri(HEALTH_PATH)
                .retrieve()
                .bodyToMono(String.class)
                .timeout(Duration.ofSeconds(10))
                .map(response -> {
                    // VLLM 健康检查端点返回 "ok" 或空响应
                    boolean available = response == null || response.isEmpty() || "ok".equalsIgnoreCase(response.trim());
                    if (available) {
                        log.debug("VLLM 服务可用");
                    } else {
                        log.warn("VLLM 服务不可用: 响应={}", response);
                    }
                    return available;
                })
                .onErrorResume(e -> {
                    log.warn("VLLM 服务健康检查失败: {}", e.getMessage());
                    return Mono.just(false);
                });
    }

    @Override
    public Mono<LLMResponse> chat(String userMessage) {
        return chat(null, userMessage);
    }

    @Override
    public Mono<LLMResponse> chat(String systemPrompt, String userMessage) {
        List<Message> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            messages.add(new SystemMessage(systemPrompt));
        }
        messages.add(new UserMessage(userMessage));
        return chat(messages);
    }

    @Override
    public Mono<LLMResponse> chat(List<Message> messages) {
        return chat(messages, Map.of());
    }

    @Override
    @Observe(
            eventType = ObserverEvent.EventType.LLM_REQUEST,
            message = "VLLM LLM 请求：model=#currentModel",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
        return Mono.fromCallable(() -> {
            try {
                List<Map<String, String>> formattedMessages = formatMessages(messages);
                Map<String, Object> requestBody = buildChatRequest(formattedMessages, parameters);

                long startTime = System.currentTimeMillis();

                @SuppressWarnings("unchecked")
                Map<String, Object> responseBody = webClient.post()
                        .uri(CHAT_COMPLETIONS_PATH)
                        .bodyValue(requestBody)
                        .retrieve()
                        .bodyToMono(Map.class)
                        .timeout(DEFAULT_TIMEOUT)
                        .block();

                long duration = System.currentTimeMillis() - startTime;

                if (responseBody == null) {
                    return LLMResponse.failure("VLLM API 返回空响应");
                }

                @SuppressWarnings("unchecked")
                List<Map<String, Object>> choices = (List<Map<String, Object>>) responseBody.get("choices");
                if (choices == null || choices.isEmpty()) {
                    return LLMResponse.failure("VLLM API 返回空的 choices");
                }

                @SuppressWarnings("unchecked")
                Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                String content = (String) message.get("content");

                String model = (String) responseBody.getOrDefault("model", currentModel);

                @SuppressWarnings("unchecked")
                Map<String, Object> usage = (Map<String, Object>) responseBody.get("usage");
                int promptTokens = 0;
                int completionTokens = 0;
                int totalTokens = 0;
                if (usage != null) {
                    promptTokens = ((Number) usage.getOrDefault("prompt_tokens", 0)).intValue();
                    completionTokens = ((Number) usage.getOrDefault("completion_tokens", 0)).intValue();
                    totalTokens = ((Number) usage.getOrDefault("total_tokens", 0)).intValue();
                }

                double cost = calculateCost(model, promptTokens, completionTokens);

                Map<String, Object> metadata = new HashMap<>();
                metadata.put("duration_ms", duration);
                metadata.put("provider", "VLLM");
                metadata.put("baseUrl", baseUrl);

                log.debug("VLLM 响应: model={}, promptTokens={}, completionTokens={}, duration={}ms",
                        model, promptTokens, completionTokens, duration);

                return new LLMResponse(content, model, promptTokens, completionTokens,
                        totalTokens, cost, metadata, true, null);

            } catch (Exception e) {
                log.error("VLLM 调用失败: {}", e.getMessage(), e);
                return LLMResponse.failure(e.getMessage());
            }
        });
    }

    @Override
    public Flux<String> chatStream(String userMessage) {
        return chatStream(null, userMessage);
    }

    @Override
    public Flux<String> chatStream(String systemPrompt, String userMessage) {
        List<Message> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            messages.add(new SystemMessage(systemPrompt));
        }
        messages.add(new UserMessage(userMessage));
        return chatStream(messages);
    }

    @Override
    public Flux<String> chatStream(List<Message> messages) {
        return chatStream(messages, Map.of());
    }

    /**
     * 流式对话（多轮，带参数）
     * 
     * @param messages 消息列表
     * @param parameters 额外参数
     * @return 响应流
     */
    public Flux<String> chatStream(List<Message> messages, Map<String, Object> parameters) {
        try {
            List<Map<String, String>> formattedMessages = formatMessages(messages);
            Map<String, Object> requestBody = buildChatRequest(formattedMessages, parameters);
            requestBody.put("stream", true);

            return webClient.post()
                    .uri(CHAT_COMPLETIONS_PATH)
                    .header("Accept", "text/event-stream")
                    .bodyValue(requestBody)
                    .exchangeToFlux(clientResponse -> {
                        if (clientResponse.statusCode().isError()) {
                            return clientResponse.bodyToMono(String.class)
                                    .flatMapMany(body -> Flux.error(new RuntimeException(
                                            "VLLM 流式请求失败: " + clientResponse.statusCode() + " body=" + body)));
                        }
                        // 使用 DataBuffer 手动解析 SSE
                        return clientResponse.bodyToFlux(DataBuffer.class)
                                .concatMap(dataBuffer -> {
                                    byte[] bytes = new byte[dataBuffer.readableByteCount()];
                                    dataBuffer.read(bytes);
                                    DataBufferUtils.release(dataBuffer);
                                    String text = new String(bytes, StandardCharsets.UTF_8);
                                    String[] lines = text.split("\n");
                                    return Flux.fromArray(lines);
                                });
                    })
                    .timeout(DEFAULT_TIMEOUT)
                    .filter(line -> line != null && line.startsWith("data: "))
                    .map(line -> line.substring(6).trim())
                    .filter(data -> !data.equals("[DONE]"))
                    .mapNotNull(data -> {
                        try {
                            @SuppressWarnings("unchecked")
                            Map<String, Object> chunk = objectMapper.readValue(data, Map.class);
                            @SuppressWarnings("unchecked")
                            List<Map<String, Object>> choices = (List<Map<String, Object>>) chunk.get("choices");
                            if (choices != null && !choices.isEmpty()) {
                                @SuppressWarnings("unchecked")
                                Map<String, Object> delta = (Map<String, Object>) choices.get(0).get("delta");
                                if (delta != null) {
                                    String content = (String) delta.get("content");
                                    if (content != null && !content.isEmpty()) {
                                        return content;
                                    }
                                }
                            }
                            return null;
                        } catch (Exception e) {
                            log.trace("解析 VLLM 流式响应 chunk 失败: {}", e.getMessage());
                            return null;
                        }
                    })
                    .filter(content -> content != null && !content.isEmpty());

        } catch (Exception e) {
            log.error("VLLM 流式调用失败: {}", e.getMessage(), e);
            return Flux.error(e);
        }
    }

    @Override
    public void registerFunction(FunctionCallback functionCallback) {
        registeredFunctions.add(functionCallback);
        log.info("VLLM 注册函数: {}", functionCallback.getName());
    }

    @Override
    public void registerFunctions(List<FunctionCallback> functionCallbacks) {
        registeredFunctions.addAll(functionCallbacks);
        log.info("VLLM 批量注册函数: {} 个", functionCallbacks.size());
    }

    @Override
    public Mono<List<ModelInfo>> getAvailableModels() {
        return webClient.get()
                .uri(MODELS_PATH)
                .retrieve()
                .bodyToMono(Map.class)
                .timeout(Duration.ofSeconds(10))
                .map(response -> {
                    List<ModelInfo> models = new ArrayList<>();
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> dataList = (List<Map<String, Object>>) response.get("data");
                    if (dataList != null) {
                        for (Map<String, Object> modelData : dataList) {
                            String modelId = (String) modelData.get("id");
                            ModelInfo info = modelInfoCache.getOrDefault(modelId,
                                    new ModelInfo(modelId, "VLLM", 32000, true, false, false, 0, 0));
                            models.add(info);
                        }
                    }
                    return models;
                })
                .onErrorResume(e -> {
                    log.warn("获取 VLLM 模型列表失败: {}", e.getMessage());
                    return Mono.just(new ArrayList<>(modelInfoCache.values()));
                });
    }

    @Override
    public ModelInfo getCurrentModel() {
        return modelInfoCache.getOrDefault(currentModel,
                new ModelInfo(currentModel, "VLLM", 32000, true, false, false, 0, 0));
    }

    @Override
    public void setModel(String modelName) {
        this.currentModel = modelName;
        log.info("VLLM 切换模型: {}", modelName);
    }

    @Override
    public Mono<Integer> countTokens(String text) {
        return Mono.just(estimateTokens(text));
    }

    @Override
    public Mono<Integer> countTokens(List<Message> messages) {
        int total = 0;
        for (Message message : messages) {
            total += estimateTokens(message.getText());
        }
        return Mono.just(total);
    }

    @Override
    public void close() {
        log.info("VLLM LLM 服务已关闭");
    }

    /**
     * 格式化消息列表为 VLLM API 所需格式
     * 
     * @param messages Spring AI 消息列表
     * @return VLLM API 格式的消息列表
     */
    private List<Map<String, String>> formatMessages(List<Message> messages) {
        List<Map<String, String>> formatted = new ArrayList<>();
        for (Message msg : messages) {
            Map<String, String> formattedMsg = new HashMap<>();
            if (msg instanceof SystemMessage) {
                formattedMsg.put("role", "system");
            } else if (msg instanceof org.springframework.ai.chat.messages.AssistantMessage) {
                formattedMsg.put("role", "assistant");
            } else {
                formattedMsg.put("role", "user");
            }
            formattedMsg.put("content", msg.getText());
            formatted.add(formattedMsg);
        }
        return formatted;
    }

    /**
     * 构建 VLLM API 聊天请求体
     * 
     * @param messages 已格式化的消息列表
     * @param parameters 额外参数
     * @return 请求体 Map
     */
    private Map<String, Object> buildChatRequest(List<Map<String, String>> messages, Map<String, Object> parameters) {
        Map<String, Object> requestBody = new HashMap<>();
        
        // 支持通过 parameters 中的 "model" 键覆盖当前模型
        if (parameters.containsKey("model") && parameters.get("model") instanceof String modelOverride
                && !modelOverride.isEmpty()) {
            requestBody.put("model", modelOverride);
        } else {
            requestBody.put("model", currentModel);
        }
        
        requestBody.put("messages", messages);
        requestBody.put("stream", false);

        // 设置默认参数
        if (parameters.containsKey("temperature")) {
            requestBody.put("temperature", ((Number) parameters.get("temperature")).doubleValue());
        } else {
            requestBody.put("temperature", 0.7);
        }
        
        if (parameters.containsKey("maxTokens")) {
            requestBody.put("max_tokens", ((Number) parameters.get("maxTokens")).intValue());
        } else {
            requestBody.put("max_tokens", 4096);
        }
        
        if (parameters.containsKey("topP")) {
            requestBody.put("top_p", ((Number) parameters.get("topP")).doubleValue());
        }

        return requestBody;
    }

    /**
     * 估算文本 Token 数量（中英文混合估算）
     * 
     * @param text 文本
     * @return 估算的 Token 数量
     */
    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int charCount = text.length();
        int chineseCount = (int) text.chars()
                .filter(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN)
                .count();
        int englishCount = charCount - chineseCount;
        return (int) Math.ceil(englishCount / 4.0 + chineseCount / 2.0);
    }

    /**
     * 计算调用成本
     * VLLM 通常是本地部署，成本为 0
     * 
     * @param model 模型名称
     * @param promptTokens 输入 Token 数
     * @param completionTokens 输出 Token 数
     * @return 成本（美元）
     */
    private double calculateCost(String model, int promptTokens, int completionTokens) {
        ModelInfo info = modelInfoCache.get(model);
        if (info == null) {
            // VLLM 本地部署，默认成本为 0
            return 0.0;
        }
        double inputCost = (promptTokens / 1000.0) * info.inputCostPer1kTokens();
        double outputCost = (completionTokens / 1000.0) * info.outputCostPer1kTokens();
        return inputCost + outputCost;
    }
}
