package com.weiransoft.woagent.core.llm;

import com.weiransoft.woagent.core.observability.annotation.Observe;
import com.weiransoft.woagent.core.observability.ObserverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.model.function.FunctionCallback;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.ollama.api.OllamaApi;
import org.springframework.ai.ollama.api.OllamaOptions;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ollama LLM 服务实现
 * 支持本地部署的 Ollama 大语言模型服务
 */
public class OllamaLLMService implements LLMService {
    
    private static final Logger log = LoggerFactory.getLogger(OllamaLLMService.class);
    
    private final OllamaApi ollamaApi;
    private ChatModel chatModel;
    private String currentModel;
    private final String baseUrl;
    private final List<FunctionCallback> registeredFunctions = new ArrayList<>();
    private final Map<String, ModelInfo> modelInfoCache = new ConcurrentHashMap<>();
    
    /**
     * 默认构造函数，使用本地默认地址
     */
    public OllamaLLMService() {
        this("http://localhost:11434", "llama3.2");
    }
    
    /**
     * 使用自定义基础URL的构造函数
     * @param baseUrl Ollama服务基础URL
     */
    public OllamaLLMService(String baseUrl) {
        this(baseUrl, "llama3.2");
    }
    
    /**
     * 完整构造函数
     * @param baseUrl Ollama服务基础URL
     * @param model 默认模型名称
     */
    public OllamaLLMService(String baseUrl, String model) {
        this.baseUrl = baseUrl;
        this.currentModel = model;
        this.ollamaApi = new OllamaApi(baseUrl);
        initializeModelInfoCache();
        initializeChatModel();
    }

    /**
     * 测试用构造函数
     */
    public OllamaLLMService(ChatModel chatModel, String model) {
        this.baseUrl = "http://localhost:11434";
        this.currentModel = model;
        this.ollamaApi = null;
        this.chatModel = chatModel;
        initializeModelInfoCache();
    }
    
    /**
     * 初始化模型信息缓存
     */
    private void initializeModelInfoCache() {
        // 添加常见Ollama模型的基本信息
        modelInfoCache.put("llama3.2", new ModelInfo("llama3.2", "Ollama", 128000, true, true, false, 0, 0));
        modelInfoCache.put("llama3.1", new ModelInfo("llama3.1", "Ollama", 128000, true, true, false, 0, 0));
        modelInfoCache.put("mistral", new ModelInfo("mistral", "Ollama", 32000, true, true, false, 0, 0));
        modelInfoCache.put("codellama", new ModelInfo("codellama", "Ollama", 16000, true, true, false, 0, 0));
        modelInfoCache.put("qwen2.5", new ModelInfo("qwen2.5", "Ollama", 32000, true, true, false, 0, 0));
        modelInfoCache.put("gemma2", new ModelInfo("gemma2", "Ollama", 8000, true, true, false, 0, 0));
        modelInfoCache.put("phi4", new ModelInfo("phi4", "Ollama", 16000, true, true, false, 0, 0));
    }
    
    /**
     * 初始化ChatModel
     */
    private void initializeChatModel() {
        try {
            // Spring AI 1.0.0-M5+ 改用无 with 前缀的新版 builder 方法
            OllamaOptions options = OllamaOptions.builder()
                    .model(currentModel)
                    .temperature(0.7)
                    .build();

            this.chatModel = OllamaChatModel.builder()
                    .ollamaApi(ollamaApi)
                    .defaultOptions(options)
                    .build();

            log.info("Ollama ChatModel 初始化成功，使用模型: {}", currentModel);
        } catch (Exception e) {
            log.error("Ollama ChatModel 初始化失败: {}", e.getMessage());
        }
    }
    
    @Override
    public String getName() {
        return "Ollama";
    }
    
    @Override
    public LLMServiceType getType() {
        return LLMServiceType.OLLAMA;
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
                ollamaApi.listModels();
                return true;
            } catch (Exception e) {
                log.warn("Ollama 服务不可用：{}", e.getMessage());
                return false;
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，ollamaApi.listModels() 是阻塞调用
    }
    
    @Override
    public Mono<LLMResponse> chat(String userMessage) {
        return chat(List.of(new UserMessage(userMessage)));
    }
    
    @Override
    public Mono<LLMResponse> chat(String systemPrompt, String userMessage) {
        return chat(List.of(
            new SystemMessage(systemPrompt),
            new UserMessage(userMessage)
        ));
    }
    
    @Override
    public Mono<LLMResponse> chat(List<Message> messages) {
        return chat(messages, Map.of());
    }
    
    @Override
    public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
        return Mono.fromCallable(() -> {
            try {
                Prompt prompt = new Prompt(messages);
                ChatResponse response = chatModel.call(prompt);

                // Spring AI 1.0.0-M5+ 改用 getText() 替代已过时的 getContent()
                String content = response.getResult().getOutput().getText();
                String model = currentModel;
                
                // 获取token使用情况
                int promptTokens = 0;
                int completionTokens = 0;
                
                if (response.getMetadata() != null && response.getMetadata().getUsage() != null) {
                    var usage = response.getMetadata().getUsage();
                    if (usage != null) {
                        // 尝试获取token使用情况，兼容不同版本的API
                        try {
                            // 尝试使用Spring AI 1.0+的API
                            promptTokens = ((Number) usage.getPromptTokens()).intValue();
                            completionTokens = ((Number) usage.getGenerationTokens()).intValue();
                        } catch (Exception e) {
                            // 回退到默认值
                            log.debug("获取token使用情况失败: {}", e.getMessage());
                        }
                    }
                }
                
                return LLMResponse.success(content, model, promptTokens, completionTokens);
            } catch (Exception e) {
                log.error("Ollama 对话失败：{}", e.getMessage());
                return LLMResponse.failure("Ollama 对话失败：" + e.getMessage());
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，chatModel.call() 是阻塞调用
    }
    
    @Override
    public Flux<String> chatStream(String userMessage) {
        return chatStream(List.of(new UserMessage(userMessage)));
    }
    
    @Override
    public Flux<String> chatStream(String systemPrompt, String userMessage) {
        return chatStream(List.of(
            new SystemMessage(systemPrompt),
            new UserMessage(userMessage)
        ));
    }
    
    @Override
    public Flux<String> chatStream(List<Message> messages) {
        return Flux.defer(() -> {
            try {
                Prompt prompt = new Prompt(messages);
                return chatModel.stream(prompt)
                    // Spring AI 1.0.0-M5+ 改用 getText() 替代已过时的 getContent()
                    .map(response -> response.getResult().getOutput().getText());
            } catch (Exception e) {
                log.error("Ollama 流式对话失败: {}", e.getMessage());
                return Flux.error(e);
            }
        });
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
        return Mono.fromCallable(() -> {
            try {
                var models = ollamaApi.listModels();
                List<ModelInfo> result = new ArrayList<>();
                for (var model : models.models()) {
                    String name = model.name();
                    ModelInfo info = modelInfoCache.getOrDefault(name, 
                        new ModelInfo(name, "Ollama", 4096, true, false, false, 0, 0));
                    result.add(info);
                }
                return result;
            } catch (Exception e) {
                log.error("获取模型列表失败：{}", e.getMessage());
                return new ArrayList<>(modelInfoCache.values());
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，ollamaApi.listModels() 是阻塞调用
    }
    
    /**
     * 获取模型信息
     * @param modelId 模型ID
     * @return 模型信息
     */
    public Mono<ModelInfo> getModelInfo(String modelId) {
        return Mono.justOrEmpty(modelInfoCache.get(modelId));
    }
    
    /**
     * 切换模型
     * @param modelId 模型ID
     * @return 是否切换成功
     */
    public Mono<Boolean> switchModel(String modelId) {
        return Mono.fromCallable(() -> {
            try {
                var models = ollamaApi.listModels();
                boolean exists = models.models().stream()
                        .anyMatch(m -> m.name().equals(modelId));
                if (exists) {
                    this.currentModel = modelId;
                    log.info("切换到模型: {}", modelId);
                    return true;
                }
                return false;
            } catch (Exception e) {
                log.error("切换模型失败：{}", e.getMessage());
                return false;
            }
        }).subscribeOn(Schedulers.boundedElastic()); // 卸载到弹性线程池，ollamaApi.listModels() 是阻塞调用
    }
    
    /**
     * 获取模型参数
     * @param modelId 模型ID
     * @return 模型参数
     */
    public Mono<Map<String, Object>> getModelParameters(String modelId) {
        return Mono.just(Map.of(
            "temperature", 0.7,
            "topP", 0.9,
            "maxTokens", 4096
        ));
    }
    
    /**
     * 更新模型参数
     * @param modelId 模型ID
     * @param parameters 参数
     * @return 是否更新成功
     */
    public Mono<Boolean> updateModelParameters(String modelId, Map<String, Object> parameters) {
        return Mono.just(true);
    }
    
    @Override
    public ModelInfo getCurrentModel() {
        return modelInfoCache.getOrDefault(currentModel, 
            new ModelInfo(currentModel, "Ollama", 128000, true, true, true, 0, 0));
    }
    
    @Override
    public void setModel(String modelName) {
        this.currentModel = modelName;
        log.info("设置当前模型: {}", modelName);
    }
    
    @Override
    public Mono<Integer> countTokens(String text) {
        // 简单的token估算：平均每个token约4个字符
        return Mono.just(text.length() / 4 + 1);
    }
    
    @Override
    public Mono<Integer> countTokens(List<Message> messages) {
        // 估算所有消息的token数
        // Spring AI 1.0.0-M5+ 改用 getText() 替代已过时的 getContent()
        int totalChars = messages.stream()
            .mapToInt(msg -> msg.getText().length())
            .sum();
        return Mono.just(totalChars / 4 + messages.size());
    }
    
    @Override
    public void close() {
        shutdown();
    }
    
    /**
     * 关闭服务
     */
    public void shutdown() {
        log.info("Ollama LLM 服务关闭");
    }
}
