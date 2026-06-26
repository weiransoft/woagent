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
 * DeepSeek LLM 服务实现
 * 
 * DeepSeek API 使用 OpenAI 兼容格式，但端点路径不同：
 * - OpenAI: /v1/chat/completions
 * - DeepSeek: /chat/completions (无 /v1/ 前缀)
 * 
 * 因此不能使用 Spring AI 的 OpenAiApi，需要直接通过 RestClient/WebClient 调用
 * 
 * 配置参数：
 *   baseUrl: https://api.deepseek.com
 *   chatPath: /chat/completions
 *   model: deepseek-v4-flash / deepseek-v4-pro
 *   contextSize: 1M tokens (128000 估算)
 *   thinking: 思考模式（可选）
 *   reasoning_effort: 推理强度（可选）
 * 
 * @author woagent
 */
public class DeepSeekLLMService implements LLMService {

    private static final Logger log = LoggerFactory.getLogger(DeepSeekLLMService.class);

    /** DeepSeek API 基础地址 */
    private static final String DEFAULT_BASE_URL = "https://api.deepseek.com";

    /** DeepSeek 对话端点路径（无 /v1/ 前缀，与 OpenAI 不同） */
    private static final String CHAT_COMPLETIONS_PATH = "/chat/completions";

    /** 默认模型 */
    private static final String DEFAULT_MODEL = "deepseek-v4-flash";

    /** 默认请求超时时间 */
    private static final Duration DEFAULT_TIMEOUT = Duration.ofSeconds(180);

    /** API Key */
    private final String apiKey;

    /** API 基础地址 */
    private final String baseUrl;

    /** 当前使用的模型名称（使用 volatile 保证线程安全） */
    private volatile String currentModel;

    /** 同步 HTTP 客户端（用于 chat） */
    private final RestClient restClient;

    /** 异步 HTTP 客户端（用于 chatStream） */
    private final WebClient webClient;

    /** 已注册的函数回调 */
    private final List<FunctionCallback> registeredFunctions = new ArrayList<>();

    /** 模型信息缓存 */
    private final Map<String, ModelInfo> modelInfoCache = new ConcurrentHashMap<>();

    /**
     * 构造 DeepSeek LLM 服务
     * 
     * @param apiKey DeepSeek API Key
     * @param baseUrl API 基础地址
     * @param model 默认模型名称
     */
    public DeepSeekLLMService(String apiKey, String baseUrl, String model) {
        this.apiKey = apiKey;
        this.baseUrl = (baseUrl != null && !baseUrl.isEmpty()) ? baseUrl : DEFAULT_BASE_URL;
        this.currentModel = (model != null && !model.isEmpty()) ? model : DEFAULT_MODEL;

        // 初始化 RestClient（同步调用）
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
        log.info("DeepSeek LLM 服务初始化完成, baseUrl={}, model={}", this.baseUrl, this.currentModel);
    }

    /**
     * 初始化模型信息缓存（含 1M 上下文）
     */
    private void initModelInfoCache() {
        modelInfoCache.put("deepseek-v4-flash",
                new ModelInfo("deepseek-v4-flash", "DeepSeek", 128000, true, true, false, 0.001, 0.004));
        modelInfoCache.put("deepseek-v4-pro",
                new ModelInfo("deepseek-v4-pro", "DeepSeek", 128000, true, true, false, 0.003, 0.012));
        modelInfoCache.put("deepseek-chat",
                new ModelInfo("deepseek-chat", "DeepSeek", 64000, true, true, false, 0.001, 0.004));
        modelInfoCache.put("deepseek-reasoner",
                new ModelInfo("deepseek-reasoner", "DeepSeek", 64000, true, true, false, 0.003, 0.012));
    }

    @Override
    public String getName() {
        return "DeepSeek";
    }

    @Override
    public LLMServiceType getType() {
        return LLMServiceType.DEEPSEEK;
    }

    @Override
    public Mono<Boolean> isAvailable() {
        return Mono.fromCallable(() -> {
            try {
                Map<String, Object> requestBody = buildChatRequest("Hi", null, null);
                String response = restClient.post()
                        .uri(CHAT_COMPLETIONS_PATH)
                        .body(requestBody)
                        .retrieve()
                        .body(String.class);
                return response != null && !response.isEmpty();
            } catch (Exception e) {
                log.warn("DeepSeek 服务不可用: {}", e.getMessage());
                return false;
            }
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
            message = "DeepSeek LLM 请求：model=#currentModel",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
        return Mono.fromCallable(() -> {
            try {
                List<Map<String, String>> formattedMessages = formatMessages(messages);

                String systemContent = null;
                String userContent = null;
                for (int i = 0; i < messages.size(); i++) {
                    Message msg = messages.get(i);
                    if (msg instanceof SystemMessage) {
                        systemContent = msg.getContent();
                    } else {
                        userContent = msg.getContent();
                    }
                }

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
                    return LLMResponse.failure("DeepSeek API 返回空响应");
                }

                @SuppressWarnings("unchecked")
                List<Map<String, Object>> choices = (List<Map<String, Object>>) responseBody.get("choices");
                if (choices == null || choices.isEmpty()) {
                    return LLMResponse.failure("DeepSeek API 返回空的 choices");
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
                metadata.put("provider", "DeepSeek");

                log.debug("DeepSeek 响应: model={}, promptTokens={}, completionTokens={}, duration={}ms",
                        model, promptTokens, completionTokens, duration);

                return new LLMResponse(content, model, promptTokens, completionTokens,
                        totalTokens, cost, metadata, true, null);

            } catch (Exception e) {
                log.error("DeepSeek 调用失败：{}", e.getMessage(), e);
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
        return chatStream(messages, Map.of());
    }

    /**
     * 流式对话（多轮，带参数，支持 model 参数覆盖）
     */
    public Flux<String> chatStream(List<Message> messages, Map<String, Object> parameters) {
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
            // 禁用 DeepSeek 思考模式，直接输出内容（避免推理 token 占用）
            requestBody.put("thinking", Map.of("type", "disabled"));

            return webClient.post()
                    .uri(CHAT_COMPLETIONS_PATH)
                    .header("Accept", "text/event-stream")
                    .bodyValue(requestBody)
                    .exchangeToFlux(clientResponse -> {
                        if (clientResponse.statusCode().isError()) {
                            return clientResponse.bodyToMono(String.class)
                                    .flatMapMany(body -> Flux.error(new RuntimeException(
                                            "DeepSeek 流式请求失败: " + clientResponse.statusCode() + " body=" + body)));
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
                            log.trace("解析流式响应 chunk 失败: {}", e.getMessage());
                            return null;
                        }
                    })
                    .filter(content -> content != null && !content.isEmpty());

        } catch (Exception e) {
            log.error("DeepSeek 流式调用失败: {}", e.getMessage(), e);
            return Flux.error(e);
        }
    }

    @Override
    public void registerFunction(FunctionCallback functionCallback) {
        registeredFunctions.add(functionCallback);
        log.info("DeepSeek 注册函数: {}", functionCallback.getName());
    }

    @Override
    public void registerFunctions(List<FunctionCallback> functionCallbacks) {
        registeredFunctions.addAll(functionCallbacks);
        log.info("DeepSeek 批量注册函数: {} 个", functionCallbacks.size());
    }

    @Override
    public Mono<List<ModelInfo>> getAvailableModels() {
        return Mono.just(new ArrayList<>(modelInfoCache.values()));
    }

    @Override
    public ModelInfo getCurrentModel() {
        return modelInfoCache.getOrDefault(currentModel,
                new ModelInfo(currentModel, "DeepSeek", 128000, true, false, false, 0, 0));
    }

    @Override
    public void setModel(String modelName) {
        this.currentModel = modelName;
        log.info("DeepSeek 切换模型: {}", modelName);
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
        log.info("DeepSeek LLM 服务已关闭");
    }

    /**
     * 使用缓存优先格式化消息执行对话（DeepSeek 专用优化）
     *
     * 直接将已格式化的 Map&lt;String, String&gt; 消息列表发送给 DeepSeek API，
     * 跳过 Spring AI Message 转换步骤，确保字节前缀的精确一致性。
     *
     * 这是实现 Reasonix Pillar 1 — Cache-First Loop 的关键路径：
     * - 不可变前缀（system + tool_specs + few_shots）在会话期间字节完全不变
     * - 仅追加日志严格按序追加，不修改旧条目
     * - 易失草稿不包含在请求中，避免污染缓存前缀
     *
     * DeepSeek 前缀缓存机制：
     * - 如果新请求的字节前缀与上一次请求完全相同，匹配部分 Token 仅收约 10% 费用
     * - 实测缓存命中率可达 99%+（参考 Reasonix 案例研究）
     *
     * @param formattedMessages 已格式化的消息列表（每个 Map 包含 role 和 content 键）
     * @param parameters        额外参数（支持 "model" 键覆盖当前模型）
     * @return LLM 响应
     */
    @Override
    public Mono<LLMResponse> chatWithCacheFirstMessages(
            List<Map<String, String>> formattedMessages, Map<String, Object> parameters) {
        return Mono.fromCallable(() -> {
            try {
                // 直接使用已格式化消息构建请求体，不经过 Spring AI Message 转换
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
                    return LLMResponse.failure("DeepSeek API 返回空响应");
                }

                @SuppressWarnings("unchecked")
                List<Map<String, Object>> choices = (List<Map<String, Object>>) responseBody.get("choices");
                if (choices == null || choices.isEmpty()) {
                    return LLMResponse.failure("DeepSeek API 返回空的 choices");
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
                long cacheHitTokens = 0;
                long cacheMissTokens = 0;
                if (usage != null) {
                    promptTokens = ((Number) usage.getOrDefault("prompt_tokens", 0)).intValue();
                    completionTokens = ((Number) usage.getOrDefault("completion_tokens", 0)).intValue();
                    totalTokens = ((Number) usage.getOrDefault("total_tokens", 0)).intValue();
                    // 提取 DeepSeek 前缀缓存统计
                    if (usage.get("prompt_cache_hit_tokens") instanceof Number hit) {
                        cacheHitTokens = hit.longValue();
                    }
                    if (usage.get("prompt_cache_miss_tokens") instanceof Number miss) {
                        cacheMissTokens = miss.longValue();
                    }
                }

                double cost = calculateCost(model, promptTokens, completionTokens);

                Map<String, Object> metadata = new HashMap<>();
                metadata.put("duration_ms", duration);
                metadata.put("provider", "DeepSeek");
                metadata.put("cache_first", true);
                metadata.put("prompt_cache_hit_tokens", cacheHitTokens);
                metadata.put("prompt_cache_miss_tokens", cacheMissTokens);
                if (cacheHitTokens + cacheMissTokens > 0) {
                    double hitRate = (double) cacheHitTokens / (cacheHitTokens + cacheMissTokens);
                    metadata.put("cache_hit_rate", hitRate);
                }

                log.debug("DeepSeek 缓存优先响应: model={}, promptTokens={}, completionTokens={}, " +
                                "cacheHit={}, cacheMiss={}, hitRate={:.1f}%, duration={}ms",
                        model, promptTokens, completionTokens,
                        cacheHitTokens, cacheMissTokens,
                        (cacheHitTokens + cacheMissTokens > 0)
                                ? (double) cacheHitTokens / (cacheHitTokens + cacheMissTokens) * 100 : 0,
                        duration);

                return new LLMResponse(content, model, promptTokens, completionTokens,
                        totalTokens, cost, metadata, true, null);

            } catch (Exception e) {
                log.error("DeepSeek 缓存优先调用失败：{}", e.getMessage(), e);
                return LLMResponse.failure(e.getMessage());
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，RestClient 是阻塞调用
    }

    /**
     * 格式化消息列表为 DeepSeek API 所需格式
     * 
     * @param messages Spring AI 消息列表
     * @return DeepSeek API 格式的消息列表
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
     * 构建 DeepSeek API 聊天请求体
     * 
     * @param messages 已格式化的消息列表
     * @param parameters 额外参数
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

        if (parameters.containsKey("temperature")) {
            requestBody.put("temperature", ((Number) parameters.get("temperature")).doubleValue());
        }
        if (parameters.containsKey("maxTokens")) {
            requestBody.put("max_tokens", ((Number) parameters.get("maxTokens")).intValue());
        }
        if (parameters.containsKey("topP")) {
            requestBody.put("top_p", ((Number) parameters.get("topP")).doubleValue());
        }

        return requestBody;
    }

    /**
     * 构建简单的 DeepSeek API 聊天请求体（用于可用性检查）
     * 
     * @param userMessage 用户消息
     * @param systemPrompt 系统提示（可选）
     * @param model 模型名称（可选）
     * @return 请求体 Map
     */
    private Map<String, Object> buildChatRequest(String userMessage, String systemPrompt, String model) {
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
     * 
     * @param model 模型名称
     * @param promptTokens 输入 Token 数
     * @param completionTokens 输出 Token 数
     * @return 成本（美元）
     */
    private double calculateCost(String model, int promptTokens, int completionTokens) {
        ModelInfo info = modelInfoCache.get(model);
        if (info == null) {
            return 0.0;
        }
        double inputCost = (promptTokens / 1000.0) * info.inputCostPer1kTokens();
        double outputCost = (completionTokens / 1000.0) * info.outputCostPer1kTokens();
        return inputCost + outputCost;
    }
}