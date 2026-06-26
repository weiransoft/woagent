package com.weiransoft.woagent.core.llm;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.function.FunctionCallback;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * OpenAI LLM 服务实现
 * 基于 Spring AI OpenAI 实现的 LLM 服务
 */
public class OpenAILLMService implements LLMService {

    private static final Logger log = LoggerFactory.getLogger(OpenAILLMService.class);

    private final ChatModel chatModel;
    private final OpenAiApi openAiApi;
    private String currentModel;
    private static final String DEFAULT_MODEL = "gpt-4o";
    private final List<FunctionCallback> registeredFunctions = new ArrayList<>();
    private final Map<String, ModelInfo> modelInfoCache = new ConcurrentHashMap<>();

    public OpenAILLMService(String apiKey) {
        this(apiKey, DEFAULT_MODEL);
    }

    public OpenAILLMService(String apiKey, String model) {
        this.openAiApi = new OpenAiApi(apiKey);
        this.currentModel = model;
        // Spring AI 1.0.0-M5+ 改用无 with 前缀的新版 builder 方法
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model)
                .temperature(0.7)
                .build();
        this.chatModel = new OpenAiChatModel(openAiApi, options);
        initModelInfoCache();
        log.info("OpenAI LLM 服务初始化完成, model={}", model);
    }

    public OpenAILLMService(String apiKey, String baseUrl, String model) {
        this.openAiApi = new OpenAiApi(baseUrl, apiKey);
        this.currentModel = model;
        // Spring AI 1.0.0-M5+ 改用无 with 前缀的新版 builder 方法
        OpenAiChatOptions options = OpenAiChatOptions.builder()
                .model(model)
                .temperature(0.7)
                .build();
        this.chatModel = new OpenAiChatModel(openAiApi, options);
        initModelInfoCache();
        log.info("OpenAI LLM 服务初始化完成, baseUrl={}, model={}", baseUrl, model);
    }

    /**
     * 测试用构造函数
     */
    public OpenAILLMService(ChatModel chatModel, String model) {
        this.openAiApi = null;
        this.chatModel = chatModel;
        this.currentModel = model;
        initModelInfoCache();
    }

    private void initModelInfoCache() {
        modelInfoCache.put("gpt-4o", new ModelInfo("gpt-4o", "OpenAI", 128000, true, true, true, 0.005, 0.015));
        modelInfoCache.put("gpt-4o-mini", new ModelInfo("gpt-4o-mini", "OpenAI", 128000, true, true, true, 0.00015, 0.0006));
        modelInfoCache.put("gpt-4-turbo", new ModelInfo("gpt-4-turbo", "OpenAI", 128000, true, true, true, 0.01, 0.03));
        modelInfoCache.put("gpt-4", new ModelInfo("gpt-4", "OpenAI", 8192, true, true, false, 0.03, 0.06));
        modelInfoCache.put("gpt-3.5-turbo", new ModelInfo("gpt-3.5-turbo", "OpenAI", 16384, true, true, false, 0.0005, 0.0015));
    }

    @Override
    public String getName() {
        return "OpenAI";
    }

    @Override
    public LLMServiceType getType() {
        return LLMServiceType.OPENAI;
    }

    /**
     * 获取 ChatModel 实例
     * @return ChatModel 实例
     */
    public ChatModel getChatModel() {
        return chatModel;
    }

    @Override
    public Mono<Boolean> isAvailable() {
        return Mono.fromCallable(() -> {
            try {
                chatModel.call("Hi");
                return true;
            } catch (Exception e) {
                log.warn("OpenAI 服务不可用: {}", e.getMessage());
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
            message = "LLM 请求：model=#currentModel",
            recordParameters = true,
            recordDuration = true,
            recordReturnValue = true,
            recordException = true
    )
    public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
        return Mono.fromCallable(() -> {
            try {
                // Spring AI 1.0.0-M5+ 改用无 with 前缀的新版 builder 方法
                OpenAiChatOptions.Builder optionsBuilder = OpenAiChatOptions.builder().model(currentModel);

                if (parameters.containsKey("temperature")) {
                    optionsBuilder.temperature(((Number) parameters.get("temperature")).doubleValue());
                }
                if (parameters.containsKey("maxTokens")) {
                    optionsBuilder.maxTokens(((Number) parameters.get("maxTokens")).intValue());
                }
                if (parameters.containsKey("topP")) {
                    optionsBuilder.topP(((Number) parameters.get("topP")).doubleValue());
                }

                if (!registeredFunctions.isEmpty()) {
                    Set<String> functionNames = new HashSet<>();
                    for (FunctionCallback callback : registeredFunctions) {
                        functionNames.add(callback.getName());
                    }
                    optionsBuilder.functions(functionNames);
                }

                Prompt prompt = new Prompt(messages, optionsBuilder.build());
                ChatResponse response = this.chatModel.call(prompt);

                // Spring AI 1.0.0-M5+ 改用 getText() 替代已过时的 getContent()
                String content = response.getResult().getOutput().getText();
                String model = currentModel;
                
                int promptTokens = 0;
                int completionTokens = 0;
                int totalTokens = 0;
                
                if (response.getMetadata().getUsage() != null) {
                    promptTokens = response.getMetadata().getUsage().getPromptTokens().intValue();
                    completionTokens = response.getMetadata().getUsage().getGenerationTokens().intValue();
                    totalTokens = response.getMetadata().getUsage().getTotalTokens().intValue();
                }
                
                double cost = calculateCost(model, promptTokens, completionTokens);
                log.debug("OpenAI 响应: model={}, promptTokens={}, completionTokens={}, cost={}", model, promptTokens, completionTokens, cost);
                
                return new LLMResponse(content, model, promptTokens, completionTokens, totalTokens, cost, Map.of(), true, null);
            } catch (Exception e) {
                log.error("OpenAI 调用失败: {}", e.getMessage(), e);
                return LLMResponse.failure(e.getMessage());
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，避免阻塞事件循环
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
        try {
            // Spring AI 1.0.0-M5+ 改用无 with 前缀的新版 builder 方法
            OpenAiChatOptions options = OpenAiChatOptions.builder()
                    .model(currentModel)
                    .temperature(0.7)
                    .build();
            // 将 options 注入到 stream 调用，以便动态控制生成参数
            return chatModel.stream(new Prompt(messages, options))
                    .map(response -> {
                        if (response != null
                                && response.getResult() != null
                                && response.getResult().getOutput() != null) {
                            // Spring AI 1.0.0-M5+ 改用 getText() 替代已过时的 getContent()
                            String content = response.getResult().getOutput().getText();
                            return content != null ? content : "";
                        }
                        return "";
                    })
                    .filter(content -> !content.isEmpty());
        } catch (Exception e) {
            log.error("OpenAI 流式调用失败: {}", e.getMessage(), e);
            return Flux.error(e);
        }
    }

    @Override
    public void registerFunction(FunctionCallback functionCallback) {
        registeredFunctions.add(functionCallback);
        log.info("注册函数: {}", functionCallback.getName());
    }

    @Override
    public void registerFunctions(List<FunctionCallback> functionCallbacks) {
        registeredFunctions.addAll(functionCallbacks);
        log.info("批量注册函数: {} 个", functionCallbacks.size());
    }

    @Override
    public Mono<List<ModelInfo>> getAvailableModels() {
        return Mono.just(new ArrayList<>(modelInfoCache.values()));
    }

    @Override
    public ModelInfo getCurrentModel() {
        return modelInfoCache.getOrDefault(currentModel, new ModelInfo(currentModel, "OpenAI", 4096, true, false, false, 0, 0));
    }

    @Override
    public void setModel(String modelName) {
        this.currentModel = modelName;
        log.info("切换模型: {}", modelName);
    }

    @Override
    public Mono<Integer> countTokens(String text) {
        return Mono.just(estimateTokens(text));
    }

    @Override
    public Mono<Integer> countTokens(List<Message> messages) {
        int total = 0;
        for (Message message : messages) {
            // Spring AI 1.0.0-M5+ 改用 getText() 替代已过时的 getContent()
            total += estimateTokens(message.getText());
        }
        return Mono.just(total);
    }

    @Override
    public void close() {
        log.info("OpenAI LLM 服务已关闭");
    }

    private int estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        int charCount = text.length();
        int chineseCount = (int) text.chars().filter(c -> Character.UnicodeScript.of(c) == Character.UnicodeScript.HAN).count();
        int englishCount = charCount - chineseCount;
        return (int) Math.ceil(englishCount / 4.0 + chineseCount / 2.0);
    }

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
