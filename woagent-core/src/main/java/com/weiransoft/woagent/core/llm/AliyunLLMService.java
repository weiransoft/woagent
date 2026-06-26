package com.weiransoft.woagent.core.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.model.function.FunctionCallback;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import io.netty.channel.ChannelOption;
import io.netty.handler.ssl.SslContext;
import io.netty.handler.ssl.SslContextBuilder;
import io.netty.handler.ssl.SslProvider;
import io.netty.handler.ssl.util.InsecureTrustManagerFactory;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import javax.net.ssl.SSLException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 阿里云 LLM 服务实现
 * 基于阿里云通义千问 API 实现的 LLM 服务
 */
public class AliyunLLMService implements LLMService {

    private static final Logger log = LoggerFactory.getLogger(AliyunLLMService.class);

    private final WebClient webClient;
    private final OpenAiChatModel chatModel;
    private final String apiKey;
    private final String baseUrl;
    private String currentModel;
    private static final String DEFAULT_MODEL = "qwen-turbo";
    private static final String DEFAULT_BASE_URL = "https://dashscope.aliyuncs.com/compatible-mode/v1";
    private final List<FunctionCallback> registeredFunctions = new ArrayList<>();
    private final Map<String, ModelInfo> modelInfoCache = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public AliyunLLMService(String apiKey) {
        this(apiKey, DEFAULT_BASE_URL, DEFAULT_MODEL);
    }

    public AliyunLLMService(String apiKey, String baseUrl) {
        this(apiKey, baseUrl, DEFAULT_MODEL);
    }

    public AliyunLLMService(String apiKey, String baseUrl, String model) {
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.currentModel = model;

        HttpClient httpClient = createHttpClient();
        ReactorClientHttpConnector connector = new ReactorClientHttpConnector(httpClient);

        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .clientConnector(connector)
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .build();

        OpenAiApi openAiApi = new OpenAiApi(baseUrl, apiKey);
        // Spring AI 1.0.0-M5+ 改用无 with 前缀的新版 builder 方法
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model)
                .temperature(0.7)
                .build();
        this.chatModel = new OpenAiChatModel(openAiApi, options);

        initModelInfoCache();
        log.info("阿里云 LLM 服务初始化完成, baseUrl={}, model={}", baseUrl, model);
    }

    private HttpClient createHttpClient() {
        try {
            SslContext sslContext = SslContextBuilder.forClient()
                    .sslProvider(SslProvider.JDK)
                    .trustManager(InsecureTrustManagerFactory.INSTANCE)
                    .protocols("TLSv1.2", "TLSv1.3")
                    .build();

            HttpClient httpClient = HttpClient.create()
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 30000)
                    .responseTimeout(Duration.ofSeconds(60))
                    .secure(sslContextSpec -> sslContextSpec.sslContext(sslContext));

            // 配置 DNS 解析器使用系统设置
            try {
                java.net.InetAddress[] addresses = java.net.InetAddress.getAllByName("localhost");
                if (addresses.length > 0) {
                    httpClient = httpClient.resolver(
                        io.netty.resolver.DefaultAddressResolverGroup.INSTANCE
                    );
                }
            } catch (Exception e) {
                // 忽略 DNS 配置错误，使用默认配置
            }

            return httpClient;
        } catch (SSLException e) {
            log.error("创建 SSL HttpClient 失败: {}", e.getMessage());
            return HttpClient.create()
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 30000)
                    .responseTimeout(Duration.ofSeconds(60));
        }
    }

    private void initModelInfoCache() {
        modelInfoCache.put("qwen-turbo", new ModelInfo("qwen-turbo", "Aliyun", 8000, true, true, false, 0.0008, 0.0008));
        modelInfoCache.put("qwen3.5-plus", new ModelInfo("qwen3.5-plus", "Aliyun", 32000, true, true, false, 0.002, 0.006));
        modelInfoCache.put("qwen-max", new ModelInfo("qwen-max", "Aliyun", 32000, true, true, false, 0.004, 0.012));
        modelInfoCache.put("qwen-max-longcontext", new ModelInfo("qwen-max-longcontext", "Aliyun", 32000, true, true, false, 0.004, 0.012));
    }

    @Override
    public String getName() {
        return "Aliyun";
    }

    @Override
    public LLMServiceType getType() {
        return LLMServiceType.CUSTOM;
    }

    /**
     * 获取 ChatModel 实例
     * @return ChatModel 实例
     */
    public OpenAiChatModel getChatModel() {
        return chatModel;
    }

    @Override
    public Mono<Boolean> isAvailable() {
        return webClient.get()
                .uri("/models")
                .retrieve()
                .bodyToMono(String.class)
                .map(response -> true)
                .timeout(Duration.ofSeconds(10))
                .onErrorReturn(false)
                .doOnSuccess(available -> {
                    if (available) {
                        log.info("阿里云服务可用");
                    } else {
                        log.warn("阿里云服务不可用");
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
            message = "LLM 请求：model=#currentModel, messagesSize=#messages.size()",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
        Map<String, Object> requestBody = buildRequestBody(messages, parameters);
        
        return webClient.post()
                .uri("/chat/completions")
                .bodyValue(requestBody)
                .retrieve()
                .bodyToMono(AliyunChatResponse.class)
                .timeout(Duration.ofSeconds(60))
                .map(response -> {
                    String content = response.choices.get(0).message.content;
                    String model = response.model;
                    int promptTokens = response.usage.promptTokens;
                    int completionTokens = response.usage.completionTokens;
                    int totalTokens = response.usage.totalTokens;
                    
                    double cost = calculateCost(model, promptTokens, completionTokens);
                    log.debug("阿里云响应: model={}, promptTokens={}, completionTokens={}, cost={}", model, promptTokens, completionTokens, cost);
                    
                    return new LLMResponse(content, model, promptTokens, completionTokens, totalTokens, cost, Map.of(), true, null);
                })
                .onErrorResume(e -> {
                    log.error("阿里云调用失败: {}", e.getMessage(), e);
                    return Mono.just(LLMResponse.failure(e.getMessage()));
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
        return Flux.create(sink -> {
            Map<String, Object> requestBody = buildRequestBody(messages, Map.of("stream", true));

            webClient.post()
                    .uri("/chat/completions")
                    .bodyValue(requestBody)
                    .retrieve()
                    .bodyToFlux(String.class)
                    .timeout(Duration.ofSeconds(60))
                    .subscribe(
                            chunk -> {
                                String content = parseSSEChunk(chunk);
                                if (content != null && !content.isEmpty()) {
                                    sink.next(content);
                                }
                            },
                            error -> {
                                log.error("阿里云流式调用失败: {}", error.getMessage(), error);
                                sink.error(error);
                            },
                            () -> sink.complete()
                    );
        });
    }

    private String parseSSEChunk(String chunk) {
        if (chunk == null || chunk.isEmpty() || chunk.startsWith("[TOOL_CALLS]")) {
            return null;
        }
        if (chunk.trim().equals("[DONE]") || chunk.trim().startsWith("data: [DONE]")) {
            return null;
        }
        if (!chunk.startsWith("data:")) {
            return null;
        }
        try {
            String json = chunk.substring(5).trim();
            com.fasterxml.jackson.databind.JsonNode node = objectMapper.readTree(json);
            var choices = node.get("choices");
            if (choices != null && choices.isArray() && choices.size() > 0) {
                var delta = choices.get(0).get("delta");
                if (delta != null && delta.has("content")) {
                    return delta.get("content").asText();
                }
            }
        } catch (Exception e) {
        }
        return null;
    }

    @Override
    public void registerFunction(FunctionCallback functionCallback) {
        registeredFunctions.add(functionCallback);
        log.info("注册函数回调: {}", functionCallback.getName());
    }

    @Override
    public void registerFunctions(List<FunctionCallback> functionCallbacks) {
        registeredFunctions.addAll(functionCallbacks);
        log.info("注册 {} 个函数回调", functionCallbacks.size());
    }

    @Override
    public Mono<List<ModelInfo>> getAvailableModels() {
        return Mono.fromCallable(() -> {
            try {
                return webClient.get()
                        .uri("/models")
                        .retrieve()
                        .bodyToMono(AliyunModelsResponse.class)
                        .timeout(Duration.ofSeconds(10))
                        .map(response -> {
                            List<ModelInfo> models = new ArrayList<>();
                            for (AliyunModelsResponse.AliyunModel model : response.data) {
                                ModelInfo modelInfo = modelInfoCache.get(model.id);
                                if (modelInfo != null) {
                                    models.add(modelInfo);
                                }
                            }
                            return models;
                        })
                        .block();
            } catch (Exception e) {
                log.warn("获取阿里云模型列表失败：{}", e.getMessage());
                return List.copyOf(modelInfoCache.values());
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，内部使用了阻塞式 HTTP 调用
    }

    @Override
    public ModelInfo getCurrentModel() {
        ModelInfo modelInfo = modelInfoCache.get(currentModel);
        if (modelInfo == null) {
            // 如果模型不在缓存中，创建一个默认的 ModelInfo
            modelInfo = new ModelInfo(currentModel, "Aliyun", 8000, true, true, false, 0.0008, 0.0008);
            log.warn("模型 {} 不在缓存中，使用默认配置", currentModel);
        }
        return modelInfo;
    }

    @Override
    public void setModel(String modelName) {
        if (modelInfoCache.containsKey(modelName)) {
            this.currentModel = modelName;
            log.info("切换模型: {}", modelName);
        } else {
            throw new IllegalArgumentException("不支持的模型: " + modelName);
        }
    }

    @Override
    public Mono<Integer> countTokens(String text) {
        return Mono.fromCallable(() -> {
            return (int) Math.ceil(text.length() / 4.0);
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池
    }

    @Override
    public Mono<Integer> countTokens(List<Message> messages) {
        return Mono.fromCallable(() -> {
            // Spring AI 1.0.0-M5+ 改用 getText() 替代已过时的 getContent()
            int totalLength = messages.stream()
                    .mapToInt(msg -> msg.getText() != null ? msg.getText().length() : 0)
                    .sum();
            return (int) Math.ceil(totalLength / 4.0);
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池
    }

    @Override
    public void close() {
        registeredFunctions.clear();
        log.info("阿里云 LLM 服务已关闭");
    }

    /**
     * 构建请求体
     */
    private Map<String, Object> buildRequestBody(List<Message> messages, Map<String, Object> parameters) {
        Map<String, Object> body = new ConcurrentHashMap<>();
        body.put("model", currentModel);
        
        List<Map<String, String>> msgs = new ArrayList<>();
        for (Message msg : messages) {
            Map<String, String> msgMap = new ConcurrentHashMap<>();
            msgMap.put("role", msg.getMessageType().getValue());
            // Spring AI 1.0.0-M5+ 改用 getText() 替代已过时的 getContent()
            msgMap.put("content", msg.getText());
            msgs.add(msgMap);
        }
        body.put("messages", msgs);
        
        if (parameters.containsKey("temperature")) {
            body.put("temperature", parameters.get("temperature"));
        }
        if (parameters.containsKey("max_tokens")) {
            body.put("max_tokens", parameters.get("max_tokens"));
        }
        if (parameters.containsKey("stream")) {
            body.put("stream", parameters.get("stream"));
        }
        
        return body;
    }

    /**
     * 计算成本
     */
    private double calculateCost(String model, int promptTokens, int completionTokens) {
        ModelInfo modelInfo = modelInfoCache.get(model);
        if (modelInfo == null) {
            return 0.0;
        }
        return (promptTokens / 1000.0) * modelInfo.inputCostPer1kTokens() +
               (completionTokens / 1000.0) * modelInfo.outputCostPer1kTokens();
    }

    /**
     * 阿里云聊天响应
     */
    private static class AliyunChatResponse {
        public String id;
        public String object;
        public long created;
        public String model;
        public List<Choice> choices;
        public Usage usage;
        
        public static class Choice {
            public int index;
            public ChatMessage message;
            public String finishReason;
            
            public static class ChatMessage {
                public String role;
                public String content;
            }
        }
        
        public static class Usage {
            public int promptTokens;
            public int completionTokens;
            public int totalTokens;
        }
    }

    /**
     * 阿里云模型响应
     */
    private static class AliyunModelsResponse {
        public String object;
        public List<AliyunModel> data;
        
        public static class AliyunModel {
            public String id;
            public String object;
            public int created;
            public String ownedBy;
        }
    }
}
