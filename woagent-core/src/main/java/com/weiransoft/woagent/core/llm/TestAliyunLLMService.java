package com.weiransoft.woagent.core.llm;

import com.weiransoft.woagent.core.cost.service.TokenCounter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 测试用的阿里云 LLM 服务
 * 用于测试 SSE 功能，不需要真实的 API 密钥
 */
public class TestAliyunLLMService implements LLMService {

    private static final Logger log = LoggerFactory.getLogger(TestAliyunLLMService.class);
    
    private static final String DEFAULT_MODEL = "qwen-turbo";
    
    private String currentModel;
    private final ModelInfo modelInfo;
    private TokenCounter tokenCounter;

    public TestAliyunLLMService() {
        this(DEFAULT_MODEL);
    }

    public TestAliyunLLMService(String model) {
        this.currentModel = model;
        this.modelInfo = new ModelInfo(model, "Aliyun", 8000, true, true, false, 0.0008, 0.0008);
        this.tokenCounter = new TokenCounter();
        log.info("测试阿里云 LLM 服务初始化完成, model={}", model);
    }

    /**
     * 设置 Token 计数器
     */
    public void setTokenCounter(TokenCounter tokenCounter) {
        this.tokenCounter = tokenCounter;
    }

    @Override
    public String getName() {
        return "Aliyun";
    }

    @Override
    public LLMServiceType getType() {
        return LLMServiceType.CUSTOM;
    }

    @Override
    public Mono<Boolean> isAvailable() {
        log.info("检查服务是否可用");
        return Mono.just(true);
    }

    @Override
    public ModelInfo getCurrentModel() {
        return modelInfo;
    }

    @Override
    public void setModel(String modelName) {
        this.currentModel = modelName;
        log.info("模型设置成功: {}", modelName);
    }

    @Override
    public Mono<List<ModelInfo>> getAvailableModels() {
        return Mono.just(List.of(
                new ModelInfo("qwen-turbo", "Aliyun", 8000, true, true, false, 0.0008, 0.0008),
                new ModelInfo("qwen3.5-plus", "Aliyun", 32000, true, true, false, 0.002, 0.006),
                new ModelInfo("qwen-max", "Aliyun", 32000, true, true, false, 0.004, 0.012),
                new ModelInfo("qwen-max-longcontext", "Aliyun", 32000, true, true, false, 0.004, 0.012)
        ));
    }

    @Override
    public void registerFunction(org.springframework.ai.model.function.FunctionCallback functionCallback) {
        log.info("注册函数回调: {}", functionCallback.getName());
    }

    @Override
    public void registerFunctions(List<org.springframework.ai.model.function.FunctionCallback> functionCallbacks) {
        log.info("注册函数回调列表: {}", functionCallbacks.size());
    }

    @Override
    public void close() {
        log.info("关闭服务");
    }

    @Override
    public Mono<LLMResponse> chat(String userMessage) {
        List<Message> messages = List.of(new UserMessage(userMessage));
        return chat(messages);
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
        log.info("执行单轮对话测试, messages={}", messages.size());
        
        // 模拟 API 响应
        String content = "这是一个测试响应，用于验证 SSE 功能。";
        String model = currentModel;
        int promptTokens = 10;
        int completionTokens = 20;
        int totalTokens = promptTokens + completionTokens;
        double cost = calculateCost(model, promptTokens, completionTokens);
        
        return Mono.just(new LLMResponse(content, model, promptTokens, completionTokens, totalTokens, cost, Map.of(), true, null));
    }

    @Override
    public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
        log.info("执行单轮对话测试（带参数）, messages={}", messages.size());
        
        // 模拟 API 响应
        String content = "这是一个测试响应，用于验证 SSE 功能。";
        String model = currentModel;
        int promptTokens = 10;
        int completionTokens = 20;
        int totalTokens = promptTokens + completionTokens;
        double cost = calculateCost(model, promptTokens, completionTokens);
        
        return Mono.just(new LLMResponse(content, model, promptTokens, completionTokens, totalTokens, cost, Map.of(), true, null));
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
        log.info("执行流式对话测试, messages={}", messages.size());
        
        // 模拟 SSE 流式响应
        return Flux.create(sink -> {
            String[] words = "这是一个测试响应，用于验证 SSE 功能。".split("");
            for (int i = 0; i < words.length; i++) {
                String word = words[i];
                sink.next(word);
                try {
                    Thread.sleep(100); // 模拟网络延迟
                } catch (InterruptedException e) {
                    sink.error(e);
                    return;
                }
            }
            sink.complete();
        });
    }

    @Override
    public Mono<Integer> countTokens(String text) {
        log.info("计算 Token 数量（文本）, text={}", text);
        
        // 使用 TokenCounter 进行更精确的 token 计算
        int tokens = tokenCounter.countInputTokens(text, currentModel);
        return Mono.just(tokens);
    }

    @Override
    public Mono<Integer> countTokens(List<Message> messages) {
        log.info("计算 Token 数量（消息列表）, messages={}", messages.size());
        
        // 计算所有消息的总 token 数
        int totalTokens = 0;
        for (Message message : messages) {
            if (message.getContent() != null) {
                totalTokens += tokenCounter.countInputTokens(message.getContent(), currentModel);
            }
        }
        return Mono.just(totalTokens);
    }

    private double calculateCost(String model, int promptTokens, int completionTokens) {
        // 根据模型类型使用不同的定价
        double inputCostPerToken = 0.0008;
        double outputCostPerToken = 0.0008;
        
        if (model.contains("plus")) {
            inputCostPerToken = 0.002;
            outputCostPerToken = 0.006;
        } else if (model.contains("max")) {
            inputCostPerToken = 0.004;
            outputCostPerToken = 0.012;
        }
        
        // 计算成本
        return (promptTokens * inputCostPerToken + completionTokens * outputCostPerToken) / 1000.0;
    }
}
