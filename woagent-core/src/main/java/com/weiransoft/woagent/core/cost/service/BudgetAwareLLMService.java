package com.weiransoft.woagent.core.cost.service;

import com.weiransoft.woagent.core.cost.model.BudgetCheckResult;
import com.weiransoft.woagent.core.llm.LLMService;
import org.reactivestreams.Publisher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.model.function.FunctionCallback;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;

/**
 * 预算感知 LLM 服务装饰器
 * 
 * 功能：
 * 1. 在 LLM 调用前检查预算和配额
 * 2. 在 LLM 调用后记录实际成本和 token 使用情况
 * 3. 支持预算超出时自动拒绝请求
 * 4. 提供详细的日志记录和警告
 * 
 * @author WoAgent
 * @version 1.0
 */
public class BudgetAwareLLMService implements LLMService {
    
    private static final Logger logger = LoggerFactory.getLogger(BudgetAwareLLMService.class);
    
    /**
     * 被装饰的实际 LLM 服务
     */
    private final LLMService delegate;
    
    /**
     * 预算管理器
     */
    private final LLMBudgetManager budgetManager;
    
    /**
     * 供应商名称
     */
    private final String providerName;
    
    /**
     * 会话 ID（用于关联成本记录）
     */
    private String sessionId;
    
    /**
     * 构造函数
     * 
     * @param delegate 实际 LLM 服务
     * @param budgetManager 预算管理器
     * @param providerName 供应商名称
     */
    public BudgetAwareLLMService(LLMService delegate, LLMBudgetManager budgetManager, String providerName) {
        this.delegate = delegate;
        this.budgetManager = budgetManager;
        this.providerName = providerName;
        this.sessionId = "session-" + System.currentTimeMillis();
        logger.info("创建预算感知 LLM 服务：provider={}, delegate={}", providerName, delegate.getName());
    }
    
    @Override
    public String getName() {
        return delegate.getName() + "-budget-aware";
    }
    
    @Override
    public LLMServiceType getType() {
        return delegate.getType();
    }
    
    @Override
    public Mono<Boolean> isAvailable() {
        return delegate.isAvailable();
    }
    
    @Override
    public Mono<LLMResponse> chat(String userMessage) {
        return chatWithBudgetCheck(List.of(new org.springframework.ai.chat.messages.UserMessage(userMessage)));
    }
    
    @Override
    public Mono<LLMResponse> chat(String systemPrompt, String userMessage) {
        List<Message> messages = List.of(
            new org.springframework.ai.chat.messages.SystemMessage(systemPrompt),
            new org.springframework.ai.chat.messages.UserMessage(userMessage)
        );
        return chatWithBudgetCheck(messages);
    }
    
    @Override
    public Mono<LLMResponse> chat(List<Message> messages) {
        return chatWithBudgetCheck(messages);
    }
    
    @Override
    public Mono<LLMResponse> chat(List<Message> messages, Map<String, Object> parameters) {
        // 如果参数中有 sessionId，使用它
        if (parameters != null && parameters.containsKey("sessionId")) {
            this.sessionId = parameters.get("sessionId").toString();
        }
        return chatWithBudgetCheck(messages);
    }
    
    /**
     * 带预算检查的聊天方法
     * 
     * @param messages 消息列表
     * @return LLM 响应
     */
    private Mono<LLMResponse> chatWithBudgetCheck(List<Message> messages) {
        return Mono.defer(() -> {
            try {
                // 1. 估算输入 token 数量
                return estimateInputTokens(messages)
                    .flatMap(inputTokens -> {
                        // 2. 检查预算
                        String modelName = delegate.getCurrentModel() != null 
                            ? delegate.getCurrentModel().name() 
                            : "default";
                        
                        BudgetCheckResult budgetCheck = budgetManager.checkBudget(
                            providerName, modelName, inputTokens, 0);
                        
                        // 3. 检查预算结果
                        if (budgetCheck.isExceeded()) {
                            logger.error("预算检查失败：{}", budgetCheck.getWarningMessage());
                            return Mono.just(LLMResponse.failure(
                                "预算超出：" + budgetCheck.getWarningMessage()));
                        }
                        
                        if (budgetCheck.isWarning()) {
                            logger.warn("预算警告：{}", budgetCheck.getWarningMessage());
                        }
                        
                        // 4. 执行实际 LLM 调用
                        return delegate.chat(messages)
                            .doOnNext(response -> {
                                // 5. 记录实际使用情况
                                if (response != null && response.success()) {
                                    recordUsage(modelName, inputTokens, 
                                        response.completionTokens(), response.cost());
                                }
                            });
                    });
            } catch (Exception e) {
                logger.error("预算感知 LLM 调用失败", e);
                return Mono.just(LLMResponse.failure("预算检查异常：" + e.getMessage()));
            }
        });
    }
    
    @Override
    public Flux<String> chatStream(String userMessage) {
        // 流式调用也需要预算检查，但记录可能不准确
        return chatStream(List.of(new org.springframework.ai.chat.messages.UserMessage(userMessage)));
    }
    
    @Override
    public Flux<String> chatStream(String systemPrompt, String userMessage) {
        return chatStream(List.of(
            new org.springframework.ai.chat.messages.SystemMessage(systemPrompt),
            new org.springframework.ai.chat.messages.UserMessage(userMessage)
        ));
    }
    
    @Override
    public Flux<String> chatStream(List<Message> messages) {
        // 流式调用也需要预算检查
        String modelName = delegate.getCurrentModel() != null 
            ? delegate.getCurrentModel().name() 
            : "default";
        
        // 估算输入 token（简化处理，每 4 个字符约 1 个 token）
        final int estimatedInputTokens = calculateEstimatedTokens(messages);
        
        // 检查预算
        BudgetCheckResult budgetCheck = budgetManager.checkBudget(
            providerName, modelName, estimatedInputTokens, 0);
        
        if (budgetCheck.isExceeded()) {
            logger.error("流式调用预算检查失败：{}", budgetCheck.getWarningMessage());
            return Flux.error(new RuntimeException("预算超出：" + budgetCheck.getWarningMessage()));
        }
        
        // 执行流式调用
        return delegate.chatStream(messages)
            .doOnComplete(() -> {
                // 流式调用完成后记录（简化处理，假设输出 100 tokens）
                recordUsage(modelName, estimatedInputTokens, 100, 0.0);
            });
    }
    
    /**
     * 计算估算的 token 数量
     * 
     * @param messages 消息列表
     * @return token 数量
     */
    private int calculateEstimatedTokens(List<Message> messages) {
        int totalTokens = 0;
        for (Message msg : messages) {
            String content = msg.getText();
            if (content != null) {
                totalTokens += content.length() / 4;
            }
        }
        return totalTokens;
    }
    
    @Override
    public void registerFunction(FunctionCallback functionCallback) {
        delegate.registerFunction(functionCallback);
    }
    
    @Override
    public void registerFunctions(List<FunctionCallback> functionCallbacks) {
        delegate.registerFunctions(functionCallbacks);
    }
    
    @Override
    public Mono<List<ModelInfo>> getAvailableModels() {
        return delegate.getAvailableModels();
    }
    
    @Override
    public ModelInfo getCurrentModel() {
        return delegate.getCurrentModel();
    }
    
    @Override
    public void setModel(String modelName) {
        delegate.setModel(modelName);
    }
    
    @Override
    public Mono<Integer> countTokens(String text) {
        return delegate.countTokens(text);
    }
    
    @Override
    public Mono<Integer> countTokens(List<Message> messages) {
        return delegate.countTokens(messages);
    }
    
    @Override
    public void close() {
        delegate.close();
    }
    
    /**
     * 估算输入 token 数量
     * 
     * @param messages 消息列表
     * @return token 数量
     */
    private Mono<Integer> estimateInputTokens(List<Message> messages) {
        try {
            // 简单估算：每 4 个字符约 1 个 token
            int totalChars = 0;
            for (Message msg : messages) {
                // 使用 getText 方法获取消息内容
                String content = msg.getText();
                if (content != null) {
                    totalChars += content.length();
                }
            }
            
            int estimatedTokens = totalChars / 4;
            logger.debug("估算输入 token 数量：chars={}, tokens={}", totalChars, estimatedTokens);
            return Mono.just(estimatedTokens);
            
        } catch (Exception e) {
            logger.warn("估算 token 数量失败，使用默认值", e);
            return Mono.just(100); // 默认估算 100 tokens
        }
    }
    
    /**
     * 记录使用情况
     * 
     * @param modelName 模型名称
     * @param inputTokens 输入 token 数量
     * @param outputTokens 输出 token 数量
     * @param cost 实际成本
     */
    private void recordUsage(String modelName, int inputTokens, int outputTokens, double cost) {
        try {
            boolean recorded = budgetManager.recordLLMCall(
                providerName, modelName, inputTokens, outputTokens,
                java.math.BigDecimal.valueOf(cost), sessionId, true);
            
            if (logger.isDebugEnabled()) {
                logger.debug("记录 LLM 使用：provider={}, model={}, input={}, output={}, cost={}, recorded={}",
                    providerName, modelName, inputTokens, outputTokens, cost, recorded);
            }
            
        } catch (Exception e) {
            logger.error("记录 LLM 使用情况失败", e);
        }
    }
    
    /**
     * 设置会话 ID
     * 
     * @param sessionId 会话 ID
     */
    public void setSessionId(String sessionId) {
        this.sessionId = sessionId;
        logger.debug("设置会话 ID: {}", sessionId);
    }
    
    /**
     * 获取会话 ID
     * 
     * @return 会话 ID
     */
    public String getSessionId() {
        return sessionId;
    }
    
    /**
     * 获取预算管理器
     * 
     * @return 预算管理器
     */
    public LLMBudgetManager getBudgetManager() {
        return budgetManager;
    }
    
    /**
     * 获取实际 LLM 服务
     * 
     * @return 实际 LLM 服务
     */
    public LLMService getDelegate() {
        return delegate;
    }
}
