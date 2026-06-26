package com.weiransoft.woagent.core.llm;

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
import org.springframework.web.client.RestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.netty.http.client.HttpClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * MokaAI LLM 服务实现
 *
 * <p>MokaAI 是一个 OpenAI 兼容的 LLM API 代理服务，支持多种模型（DeepSeek、Claude 等）。
 * 通过统一的 API 端点提供对多个模型供应商的访问，支持 Prompt Cache（前缀缓存）优化。</p>
 *
 * <p>MokaAI API 使用 OpenAI 兼容格式，端点路径与 OpenAI 一致：
 * <ul>
 *   <li>对话端点：/v1/chat/completions</li>
 *   <li>模型列表端点：/v1/models</li>
 * </ul></p>
 *
 * <p>核心特性：</p>
 * <ul>
 *   <li><b>多模型代理</b>：通过统一的 MokaAI API 访问 DeepSeek、Claude 等模型</li>
 *   <li><b>Cache-First 优化</b>：支持 Prompt Cache 前缀缓存，实现 chatWithCacheFirstMessages() 方法</li>
 *   <li><b>缓存命中率统计</b>：提取 prompt_cache_hit_tokens / prompt_cache_miss_tokens 并写入 metadata</li>
 *   <li><b>多 Key 轮询</b>：配合 LLMServiceManager 实现多 API Key 轮询</li>
 * </ul>
 *
 * <p>使用 RestClient 进行同步调用，WebClient 进行流式调用，不使用 Spring AI 的 OpenAiChatModel，
 * 以获得更灵活的控制和缓存一致性保证。</p>
 *
 * @author woagent
 * @since 2026-06-26
 */
public class MokaAILLMService implements LLMService {

    private static final Logger log = LoggerFactory.getLogger(MokaAILLMService.class);

    /** MokaAI API 默认基础地址 */
    private static final String DEFAULT_BASE_URL = "https://api.moka-ai.com";

    /** MokaAI 对话端点路径（OpenAI 兼容） */
    private static final String CHAT_COMPLETIONS_PATH = "/v1/chat/completions";

    /** 默认模型 */
    private static final String DEFAULT_MODEL = "deepseek-v4-flash";

    /** 默认请求超时时间 */
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(180);

    /** API Key */
    private final String apiKey;

    /** API 基础地址 */
    private final String baseUrl;

    /** 当前使用的模型名称（使用 volatile 保证线程安全可见性） */
    private volatile String currentModel;

    /** 同步 HTTP 客户端（用于非流式 chat 调用） */
    private final RestClient restClient;

    /** 异步 HTTP 客户端（用于流式 chatStream 调用） */
    private final WebClient webClient;

    /** 已注册的函数回调列表 */
    private final List<FunctionCallback> registeredFunctions = new ArrayList<>();

    /** 模型信息缓存（线程安全的 ConcurrentHashMap） */
    private final Map<String, ModelInfo> modelInfoCache = new ConcurrentHashMap<>();

    /**
     * 构造 MokaAI LLM 服务
     *
     * @param apiKey  MokaAI API Key
     * @param baseUrl API 基础地址（如果为空则使用默认地址）
     * @param model   默认模型名称（如果为空则使用默认模型）
     */
    public MokaAILLMService(String apiKey, String baseUrl, String model) {
        this.apiKey = apiKey;
        this.baseUrl = (baseUrl != null && !baseUrl.isEmpty()) ? baseUrl : DEFAULT_BASE_URL;
        this.currentModel = (model != null && !model.isEmpty()) ? model : DEFAULT_MODEL;

        // 初始化 RestClient（同步阻塞调用）
        this.restClient = RestClient.builder()
                .baseUrl(this.baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .build();

        // 初始化 WebClient（异步流式调用），使用 JVM DNS 解析器避免 Netty DNS 兼容问题
        this.webClient = WebClient.builder()
                .clientConnector(new ReactorClientHttpConnector(
                        HttpClient.create().resolver(DefaultAddressResolverGroup.INSTANCE)))
                .baseUrl(this.baseUrl)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .build();

        initModelInfoCache();
        log.info("MokaAI LLM 服务初始化完成, baseUrl={}, model={}", this.baseUrl, this.currentModel);
    }

    /**
     * 初始化模型信息缓存
     * <p>MokaAI 代理的模型计费与原始供应商不同，使用 MokaAI 自己的定价模型。
     * 缓存中包含了通过 MokaAI 代理可用的主要模型及其定价信息。</p>
     */
    private void initModelInfoCache() {
        // DeepSeek 系列（通过 MokaAI 代理）
        modelInfoCache.put("deepseek-v4-flash",
                new ModelInfo("deepseek-v4-flash", "MokaAI", 128000, true, true, false, 0.001, 0.004));
        modelInfoCache.put("deepseek-v4-pro",
                new ModelInfo("deepseek-v4-pro", "MokaAI", 128000, true, true, false, 0.003, 0.012));
        modelInfoCache.put("deepseek-r1",
                new ModelInfo("deepseek-r1", "MokaAI", 128000, true, true, false, 0.003, 0.012));
        modelInfoCache.put("deepseek-v3",
                new ModelInfo("deepseek-v3", "MokaAI", 128000, true, true, false, 0.001, 0.004));

        // Claude 系列（通过 MokaAI 代理）
        modelInfoCache.put("claude-sonnet-4-20250514",
                new ModelInfo("claude-sonnet-4-20250514", "MokaAI", 200000, true, true, true, 0.003, 0.015));
        modelInfoCache.put("claude-3.5-sonnet",
                new ModelInfo("claude-3.5-sonnet", "MokaAI", 200000, true, true, true, 0.003, 0.015));
        modelInfoCache.put("claude-3-opus",
                new ModelInfo("claude-3-opus", "MokaAI", 200000, true, true, true, 0.015, 0.075));

        // GLM 系列（通过 MokaAI 代理）
        modelInfoCache.put("glm-4",
                new ModelInfo("glm-4", "MokaAI", 128000, true, true, false, 0.001, 0.001));
        modelInfoCache.put("glm-4-flash",
                new ModelInfo("glm-4-flash", "MokaAI", 128000, true, true, false, 0.0005, 0.0005));

        // 通用代理模型（model 名称以 moka/ 前缀时使用）
        modelInfoCache.put("moka-default",
                new ModelInfo("moka-default", "MokaAI", 128000, true, true, false, 0.001, 0.004));
    }

    @Override
    public String getName() {
        return "MokaAI";
    }

    @Override
    public LLMServiceType getType() {
        return LLMServiceType.MOKA;
    }

    @Override
    public Mono<Boolean> isAvailable() {
        return Mono.fromCallable(() -> {
            try {
                // 发送一个最小化的请求来验证服务可用性
                Map<String, Object> requestBody = buildSimpleChatRequest("Hi", null, null);
                String response = restClient.post()
                        .uri(CHAT_COMPLETIONS_PATH)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);
                return response != null && !response.isEmpty();
            } catch (Exception e) {
                log.warn("MokaAI 服务不可用: {}", e.getMessage());
                return false;
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，避免阻塞事件循环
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
            message = "MokaAI LLM 请求：model=#currentModel",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
        return Mono.fromCallable(() -> {
            try {
                // 将 Spring AI Message 列表格式化为 MokaAI API 所需的格式
                List<Map<String, String>> formattedMessages = formatMessages(messages);

                // 构建请求体
                Map<String, Object> requestBody = buildChatRequestWithMessages(
                        formattedMessages, parameters);

                long startTime = System.currentTimeMillis();

                // 通过 RestClient 发送同步 POST 请求
                @SuppressWarnings("unchecked")
                Map<String, Object> responseBody = restClient.post()
                        .uri(CHAT_COMPLETIONS_PATH)
                        .body(requestBody)
                        .retrieve()
                        .body(Map.class);

                long duration = System.currentTimeMillis() - startTime;

                if (responseBody == null) {
                    return LLMResponse.failure("MokaAI API 返回空响应");
                }

                // 解析响应中的 choices
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> choices = (List<Map<String, Object>>) responseBody.get("choices");
                if (choices == null || choices.isEmpty()) {
                    return LLMResponse.failure("MokaAI API 返回空的 choices");
                }

                @SuppressWarnings("unchecked")
                Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                String content = (String) message.get("content");

                String model = (String) responseBody.getOrDefault("model", currentModel);

                // 解析 usage 信息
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
                metadata.put("provider", "MokaAI");

                log.debug("MokaAI 响应: model={}, promptTokens={}, completionTokens={}, duration={}ms, cost={}",
                        model, promptTokens, completionTokens, duration, cost);

                return new LLMResponse(content, model, promptTokens, completionTokens,
                        totalTokens, cost, metadata, true, null);

            } catch (Exception e) {
                log.error("MokaAI 调用失败：{}", e.getMessage(), e);
                return LLMResponse.failure(e.getMessage());
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，RestClient 是阻塞调用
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
        return chatStreamWithParams(messages, Map.of());
    }

    /**
     * 流式对话（多轮，带参数，支持 model 参数覆盖）
     * <p>使用 WebClient 发送 SSE（Server-Sent Events）流式请求，
     * 手动解析 SSE 数据流，逐 chunk 提取 content 并推送给下游。</p>
     *
     * @param messages   消息列表
     * @param parameters 额外参数（支持 "model" 键覆盖当前模型）
     * @return 流式内容 Flux
     */
    private Flux<String> chatStreamWithParams(List<Message> messages, Map<String, Object> parameters) {
        try {
            List<Map<String, String>> formattedMessages = formatMessages(messages);

            Map<String, Object> requestBody = new HashMap<>();
            // 支持通过 parameters 中的 "model" 键覆盖当前模型
            if (parameters.containsKey("model") && parameters.get("model") instanceof String modelOverride
                    && !modelOverride.isEmpty()) {
                requestBody.put("model", modelOverride);
            } else {
                requestBody.put("model", currentModel);
            }
            requestBody.put("messages", formattedMessages);
            requestBody.put("stream", true);
            requestBody.put("max_tokens", 4096);

            return webClient.post()
                    .uri(CHAT_COMPLETIONS_PATH)
                    .header("Accept", "text/event-stream")
                    .bodyValue(requestBody)
                    .exchangeToFlux(clientResponse -> {
                        if (clientResponse.statusCode().isError()) {
                            return clientResponse.bodyToMono(String.class)
                                    .flatMapMany(body -> Flux.error(new RuntimeException(
                                            "MokaAI 流式请求失败: " + clientResponse.statusCode()
                                                    + " body=" + body)));
                        }
                        // 使用 DataBuffer 手动解析 SSE，避免 bodyToFlux(String.class) 的兼容问题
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
                            Map<String, Object> chunk = new com.fasterxml.jackson.databind.ObjectMapper()
                                    .readValue(data, Map.class);
                            @SuppressWarnings("unchecked")
                            List<Map<String, Object>> choices =
                                    (List<Map<String, Object>>) chunk.get("choices");
                            if (choices != null && !choices.isEmpty()) {
                                @SuppressWarnings("unchecked")
                                Map<String, Object> delta =
                                        (Map<String, Object>) choices.get(0).get("delta");
                                if (delta != null) {
                                    String content = (String) delta.get("content");
                                    if (content != null && !content.isEmpty()) {
                                        return content;
                                    }
                                }
                            }
                            return null;
                        } catch (Exception e) {
                            log.trace("解析流式响应 chunk 失败: {}", e.getMessage());
                            return null;
                        }
                    })
                    .filter(content -> content != null && !content.isEmpty());

        } catch (Exception e) {
            log.error("MokaAI 流式调用失败: {}", e.getMessage(), e);
            return Flux.error(e);
        }
    }

    @Override
    public void registerFunction(FunctionCallback functionCallback) {
        registeredFunctions.add(functionCallback);
        log.info("MokaAI 注册函数: {}", functionCallback.getName());
    }

    @Override
    public void registerFunctions(List<FunctionCallback> functionCallbacks) {
        registeredFunctions.addAll(functionCallbacks);
        log.info("MokaAI 批量注册函数: {} 个", functionCallbacks.size());
    }

    @Override
    public Mono<List<ModelInfo>> getAvailableModels() {
        return Mono.just(new ArrayList<>(modelInfoCache.values()));
    }

    @Override
    public ModelInfo getCurrentModel() {
        return modelInfoCache.getOrDefault(currentModel,
                new ModelInfo(currentModel, "MokaAI", 128000, true, false, false, 0, 0));
    }

    @Override
    public void setModel(String modelName) {
        this.currentModel = modelName;
        log.info("MokaAI 切换模型: {}", modelName);
    }

    @Override
    public Mono<Integer> countTokens(String text) {
        return Mono.just(estimateTokens(text));
    }

    @Override
    public Mono<Integer> countTokens(List<Message> messages) {
        int total = 0;
        for (Message message : messages) {
            total += estimateTokens(message.getContent());
        }
        return Mono.just(total);
    }

    @Override
    public void close() {
        log.info("MokaAI LLM 服务已关闭");
    }

    /**
     * 使用缓存优先格式化消息执行对话（MokaAI 专用优化）
     *
     * <p>直接将已格式化的 Map&lt;String, String&gt; 消息列表发送给 MokaAI API，
     * 跳过 Spring AI Message 转换步骤，确保字节前缀的精确一致性。</p>
     *
     * <p>这是实现 Cache-First Loop 的关键路径：
     * <ul>
     *   <li>不可变前缀（system + tool_specs + few_shots）在会话期间字节完全不变</li>
     *   <li>仅追加日志严格按序追加，不修改旧条目</li>
     *   <li>易失草稿不包含在请求中，避免污染缓存前缀</li>
     * </ul></p>
     *
     * <p>MokaAI 代理的 DeepSeek/Claude 模型前缀缓存机制：
     * <ul>
     *   <li>如果新请求的字节前缀与上一次请求完全相同，匹配部分 Token 仅收约 10% 费用</li>
     *   <li>实测缓存命中率可达 99%+（参考 Reasonix 案例研究）</li>
     *   <li>响应中提取 prompt_cache_hit_tokens / prompt_cache_miss_tokens 写入 metadata</li>
     * </ul></p>
     *
     * @param formattedMessages 已格式化的消息列表（每个 Map 包含 role 和 content 键）
     * @param parameters        额外参数（支持 "model" 键覆盖当前模型）
     * @return LLM 响应（metadata 中包含 cache_first=true 和缓存命中率统计）
     */
    @Override
    public Mono<LLMResponse> chatWithCacheFirstMessages(
            List<Map<String, String>> formattedMessages, Map<String, Object> parameters) {
        return Mono.fromCallable(() -> {
            try {
                // 直接使用已格式化消息构建请求体，不经过 Spring AI Message 转换
                // 这确保了字节前缀的精确一致性，是 Prompt Cache 命中的关键
                Map<String, Object> requestBody = buildChatRequestWithMessages(
                        formattedMessages, parameters);

                long startTime = System.currentTimeMillis();

                @SuppressWarnings("unchecked")
                Map<String, Object> responseBody = restClient.post()
                        .uri(CHAT_COMPLETIONS_PATH)
                        .body(requestBody)
                        .retrieve()
                        .body(Map.class);

                long duration = System.currentTimeMillis() - startTime;

                if (responseBody == null) {
                    return LLMResponse.failure("MokaAI API 返回空响应");
                }

                @SuppressWarnings("unchecked")
                List<Map<String, Object>> choices = (List<Map<String, Object>>) responseBody.get("choices");
                if (choices == null || choices.isEmpty()) {
                    return LLMResponse.failure("MokaAI API 返回空的 choices");
                }

                @SuppressWarnings("unchecked")
                Map<String, Object> message = (Map<String, Object>) choices.get(0).get("message");
                String content = (String) message.get("content");

                String model = (String) responseBody.getOrDefault("model", currentModel);

                // 解析 usage 信息，包括前缀缓存统计
                @SuppressWarnings("unchecked")
                Map<String, Object> usage = (Map<String, Object>) responseBody.get("usage");
                int promptTokens = 0;
                int completionTokens = 0;
                int totalTokens = 0;
                long cacheHitTokens = 0;
                long cacheMissTokens = 0;
                if (usage != null) {
                    promptTokens = ((Number) usage.getOrDefault("prompt_tokens", 0)).intValue();
                    completionTokens = ((Number) usage.getOrDefault("completion_tokens", 0)).intValue();
                    totalTokens = ((Number) usage.getOrDefault("total_tokens", 0)).intValue();
                    // 提取 MokaAI 代理返回的前缀缓存统计信息
                    // prompt_cache_hit_tokens: 命中缓存的 prompt token 数量
                    if (usage.get("prompt_cache_hit_tokens") instanceof Number hit) {
                        cacheHitTokens = hit.longValue();
                    }
                    // prompt_cache_miss_tokens: 未命中缓存的 prompt token 数量
                    if (usage.get("prompt_cache_miss_tokens") instanceof Number miss) {
                        cacheMissTokens = miss.longValue();
                    }
                }

                double cost = calculateCost(model, promptTokens, completionTokens);

                Map<String, Object> metadata = new HashMap<>();
                metadata.put("duration_ms", duration);
                metadata.put("provider", "MokaAI");
                metadata.put("cache_first", true);
                metadata.put("prompt_cache_hit_tokens", cacheHitTokens);
                metadata.put("prompt_cache_miss_tokens", cacheMissTokens);
                // 计算缓存命中率
                if (cacheHitTokens + cacheMissTokens > 0) {
                    double hitRate = (double) cacheHitTokens / (cacheHitTokens + cacheMissTokens);
                    metadata.put("cache_hit_rate", hitRate);
                }

                log.debug("MokaAI 缓存优先响应: model={}, promptTokens={}, completionTokens={}, " +
                                "cacheHit={}, cacheMiss={}, hitRate={:.1f}%, duration={}ms",
                        model, promptTokens, completionTokens,
                        cacheHitTokens, cacheMissTokens,
                        (cacheHitTokens + cacheMissTokens > 0)
                                ? (double) cacheHitTokens / (cacheHitTokens + cacheMissTokens) * 100 : 0,
                        duration);

                return new LLMResponse(content, model, promptTokens, completionTokens,
                        totalTokens, cost, metadata, true, null);

            } catch (Exception e) {
                log.error("MokaAI 缓存优先调用失败：{}", e.getMessage(), e);
                return LLMResponse.failure(e.getMessage());
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，RestClient 是阻塞调用
    }

    /**
     * 格式化 Spring AI 消息列表为 MokaAI API 所需格式
     * <p>将 Spring AI 的 Message 对象转换为 role+content 的 Map 格式，
     * 这是 MokaAI（OpenAI 兼容）API 的标准消息格式。</p>
     *
     * @param messages Spring AI 消息列表
     * @return MokaAI API 格式的消息列表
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
            formattedMsg.put("content", msg.getContent());
            formatted.add(formattedMsg);
        }
        return formatted;
    }

    /**
     * 构建 MokaAI API 聊天请求体
     * <p>根据已格式化的消息列表和额外参数构建标准 OpenAI 兼容的请求体。
     * 支持通过 parameters 中的 "model" 键覆盖当前模型，实现按请求动态选模型。</p>
     *
     * @param messages   已格式化的消息列表
     * @param parameters 额外参数（temperature, maxTokens, topP, model 等）
     * @return 请求体 Map
     */
    private Map<String, Object> buildChatRequestWithMessages(
            List<Map<String, String>> messages, Map<String, Object> parameters) {
        Map<String, Object> requestBody = new HashMap<>();
        // 支持通过 parameters 中的 "model" 键覆盖当前模型，实现按请求动态选模型
        if (parameters.containsKey("model") && parameters.get("model") instanceof String modelOverride
                && !modelOverride.isEmpty()) {
            requestBody.put("model", modelOverride);
        } else {
            requestBody.put("model", currentModel);
        }
        requestBody.put("messages", messages);
        requestBody.put("stream", false);

        // 可选参数：temperature（温度，控制输出随机性）
        if (parameters.containsKey("temperature")) {
            requestBody.put("temperature", ((Number) parameters.get("temperature")).doubleValue());
        }
        // 可选参数：max_tokens（最大输出 token 数）
        if (parameters.containsKey("maxTokens")) {
            requestBody.put("max_tokens", ((Number) parameters.get("maxTokens")).intValue());
        }
        // 可选参数：top_p（核采样参数）
        if (parameters.containsKey("topP")) {
            requestBody.put("top_p", ((Number) parameters.get("topP")).doubleValue());
        }
        // 可选参数：functions（函数调用定义）
        if (!registeredFunctions.isEmpty() && parameters.containsKey("functions")) {
            requestBody.put("functions", parameters.get("functions"));
        }

        return requestBody;
    }

    /**
     * 构建简单的 MokaAI API 聊天请求体（用于可用性检查）
     * <p>发送一个最小化的请求，max_tokens 设置为 5 以减少资源消耗。</p>
     *
     * @param userMessage  用户消息
     * @param systemPrompt 系统提示（可选）
     * @param model        模型名称（可选，为 null 时使用当前模型）
     * @return 请求体 Map
     */
    private Map<String, Object> buildSimpleChatRequest(String userMessage, String systemPrompt, String model) {
        Map<String, Object> requestBody = new HashMap<>();
        requestBody.put("model", model != null ? model : currentModel);
        requestBody.put("stream", false);
        requestBody.put("max_tokens", 5);

        List<Map<String, String>> messages = new ArrayList<>();
        if (systemPrompt != null && !systemPrompt.isEmpty()) {
            Map<String, String> sysMsg = new HashMap<>();
            sysMsg.put("role", "system");
            sysMsg.put("content", systemPrompt);
            messages.add(sysMsg);
        }
        Map<String, String> userMsg = new HashMap<>();
        userMsg.put("role", "user");
        userMsg.put("content", userMessage);
        messages.add(userMsg);

        requestBody.put("messages", messages);
        return requestBody;
    }

    /**
     * 估算文本 Token 数量（中英文混合估算）
     * <p>使用经验公式估算 Token 数量：
     * <ul>
     *   <li>英文/数字：约每 4 个字符对应 1 个 token</li>
     *   <li>中文：约每 2 个字符对应 1 个 token</li>
     * </ul>
     * 注意：这是粗略估算，实际 token 数量取决于具体的分词器。</p>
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
     * <p>根据模型名称和 token 使用量计算调用成本（美元）。
     * 从 modelInfoCache 中获取对应模型的定价信息进行计算。</p>
     *
     * @param model            模型名称
     * @param promptTokens     输入 Token 数
     * @param completionTokens 输出 Token 数
     * @return 成本（美元）
     */
    private double calculateCost(String model, int promptTokens, int completionTokens) {
        ModelInfo info = modelInfoCache.get(model);
        if (info == null) {
            // 如果模型不在缓存中，尝试使用默认模型的定价
            info = modelInfoCache.get("moka-default");
            if (info == null) {
                return 0.0;
            }
        }
        double inputCost = (promptTokens / 1000.0) * info.inputCostPer1kTokens();
        double outputCost = (completionTokens / 1000.0) * info.outputCostPer1kTokens();
        return inputCost + outputCost;
    }
}