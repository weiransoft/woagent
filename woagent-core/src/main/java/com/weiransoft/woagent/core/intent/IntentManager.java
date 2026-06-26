package com.weiransoft.woagent.core.intent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 意图管理器
 * 统一管理意图的识别、验证和执行
 * 
 * 主要功能：
 * 1. 意图类型验证
 * 2. 意图参数验证
 * 3. 意图执行调度
 * 4. 动态注册意图处理器
 * 
 * @since 1.0.0
 */
@Component
public class IntentManager {
    
    private static final Logger log = LoggerFactory.getLogger(IntentManager.class);
    
    private final IntentConfig intentConfig;
    private final IntentHandlerRegistry handlerRegistry;
    
    @Autowired
    public IntentManager(IntentConfig intentConfig, IntentHandlerRegistry handlerRegistry) {
        this.intentConfig = intentConfig;
        this.handlerRegistry = handlerRegistry;
        log.info("IntentManager initialized");
    }
    
    /**
     * 验证意图类型是否有效
     * 
     * @param typeName 意图类型名称
     * @return 验证结果
     */
    public ValidationResult validateIntentType(String typeName) {
        if (typeName == null || typeName.trim().isEmpty()) {
            return ValidationResult.failure("意图类型不能为空");
        }
        
        // 检查是否是有效的内置类型
        IntentType type = IntentType.fromName(typeName);
        if (type != null) {
            // 检查是否启用
            if (!intentConfig.isTypeEnabled(typeName)) {
                return ValidationResult.failure("意图类型 " + typeName + " 未启用");
            }
            return ValidationResult.success();
        }
        
        // 检查是否是自定义类型
        if (intentConfig.isCustomType(typeName)) {
            return ValidationResult.success();
        }
        
        // 严格模式下拒绝未知类型
        if (intentConfig.isStrictMode()) {
            return ValidationResult.failure("未知的意图类型：" + typeName);
        }
        
        // 非严格模式下允许未知类型
        log.warn("Unknown intent type: {}. Allowed in non-strict mode", typeName);
        return ValidationResult.success();
    }
    
    /**
     * 验证意图参数
     * 
     * @param typeName 意图类型名称
     * @param parameters 参数 Map
     * @return 验证结果
     */
    public ValidationResult validateParameters(String typeName, Map<String, Object> parameters) {
        // 使用 IntentConfig 验证
        IntentConfig.ValidationResult configResult = intentConfig.validateParameters(typeName, parameters);
        if (!configResult.isSuccess()) {
            return ValidationResult.failure(configResult.getMessage());
        }
        
        // 如果有注册的处理器，使用处理器验证
        IntentHandler<?> handler = handlerRegistry.getHandler(typeName);
        if (handler != null) {
            IntentHandler.ValidationResult handlerResult = handler.validateParameters(parameters);
            if (!handlerResult.isValid()) {
                return ValidationResult.failure(handlerResult.getMessage());
            }
        }
        
        return ValidationResult.success();
    }
    
    /**
     * 执行意图
     * 
     * @param typeName 意图类型名称
     * @param parameters 参数 Map
     * @param userId 用户 ID
     * @return 执行结果的 CompletableFuture
     */
    @SuppressWarnings("unchecked")
    public <T> CompletableFuture<IntentHandler.IntentResult<T>> executeIntent(
            String typeName, 
            Map<String, Object> parameters,
            String userId) {
        
        log.info("Executing intent: {} for user: {}", typeName, userId);
        
        // 1. 验证意图类型
        ValidationResult typeValidation = validateIntentType(typeName);
        if (!typeValidation.isValid()) {
            CompletableFuture<IntentHandler.IntentResult<T>> future = new CompletableFuture<>();
            future.complete(IntentHandler.IntentResult.failure(typeValidation.getMessage()));
            return future;
        }
        
        // 2. 验证参数
        ValidationResult paramValidation = validateParameters(typeName, parameters);
        if (!paramValidation.isValid()) {
            CompletableFuture<IntentHandler.IntentResult<T>> future = new CompletableFuture<>();
            future.complete(IntentHandler.IntentResult.failure(paramValidation.getMessage()));
            return future;
        }
        
        // 3. 查找处理器
        IntentHandler<T> handler = (IntentHandler<T>) handlerRegistry.getHandler(typeName);
        if (handler == null) {
            log.warn("No handler registered for intent type: {}", typeName);
            CompletableFuture<IntentHandler.IntentResult<T>> future = new CompletableFuture<>();
            future.complete(IntentHandler.IntentResult.failure("未找到意图处理器：" + typeName));
            return future;
        }
        
        // 4. 创建执行上下文
        IntentHandler.IntentContext context = new IntentHandler.IntentContext(typeName, parameters);
        context.setUserId(userId);
        
        // 5. 执行意图
        long startTime = System.currentTimeMillis();
        return handler.execute(context)
            .thenApply(result -> {
                // 设置执行时间
                long executionTime = System.currentTimeMillis() - startTime;
                log.info("Intent {} executed in {}ms, success: {}", 
                    typeName, executionTime, result.isSuccess());
                return result;
            });
    }
    
    /**
     * 执行意图（带会话 ID）
     * 
     * @param typeName 意图类型名称
     * @param parameters 参数 Map
     * @param userId 用户 ID
     * @param sessionId 会话 ID
     * @return 执行结果的 CompletableFuture
     */
    @SuppressWarnings("unchecked")
    public <T> CompletableFuture<IntentHandler.IntentResult<T>> executeIntent(
            String typeName, 
            Map<String, Object> parameters,
            String userId,
            String sessionId) {
        
        CompletableFuture<IntentHandler.IntentResult<T>> future = 
            executeIntent(typeName, parameters, userId);
        
        return future.thenApply(result -> {
            // 可以在这里添加会话相关的处理
            return result;
        });
    }
    
    /**
     * 注册意图处理器
     * 
     * @param typeName 意图类型名称
     * @param handler 处理器实例
     * @return 被替换的旧处理器
     */
    @SuppressWarnings("unchecked")
    public <T> IntentHandler<T> registerHandler(String typeName, IntentHandler<T> handler) {
        // 验证类型名称
        if (!IntentType.isValid(typeName) && !intentConfig.isCustomType(typeName)) {
            log.warn("Registering handler for unknown intent type: {}", typeName);
        }
        
        return handlerRegistry.register(typeName, handler);
    }
    
    /**
     * 移除意图处理器
     * 
     * @param typeName 意图类型名称
     * @return 被移除的处理器
     */
    @SuppressWarnings("unchecked")
    public <T> IntentHandler<T> removeHandler(String typeName) {
        return handlerRegistry.removeHandler(typeName);
    }
    
    /**
     * 检查是否有注册的处理器
     * 
     * @param typeName 意图类型名称
     * @return 是否已注册
     */
    public boolean hasHandler(String typeName) {
        return handlerRegistry.hasHandler(typeName);
    }
    
    /**
     * 获取所有已注册的意图类型
     * 
     * @return 类型名称集合
     */
    public java.util.Set<String> getRegisteredIntentTypes() {
        return handlerRegistry.getRegisteredIntentTypes();
    }
    
    /**
     * 动态添加自定义意图类型并注册处理器
     * 
     * @param name 类型名称
     * @param description 类型描述
     * @param parameters 参数列表
     * @param requiresAuth 是否需要认证
     * @param handler 处理器实例
     * @return 是否添加成功
     */
    @SuppressWarnings("unchecked")
    public <T> boolean addCustomIntentType(String name, String description,
                                           java.util.List<String> parameters, 
                                           boolean requiresAuth,
                                           IntentHandler<T> handler) {
        // 添加自定义类型
        boolean added = intentConfig.addCustomIntentType(name, description, parameters, requiresAuth);
        if (added && handler != null) {
            // 注册处理器
            registerHandler(name, handler);
        }
        return added;
    }
    
    /**
     * 获取启用的意图类型列表
     * 
     * @return 启用的意图类型
     */
    public java.util.List<IntentType> getEnabledIntentTypes() {
        return intentConfig.getEnabledIntentTypes();
    }
    
    /**
     * 获取意图配置
     * 
     * @return 意图配置
     */
    public IntentConfig getIntentConfig() {
        return intentConfig;
    }
    
    /**
     * 获取处理器注册表
     * 
     * @return 处理器注册表
     */
    public IntentHandlerRegistry getHandlerRegistry() {
        return handlerRegistry;
    }
    
    /**
     * 验证结果
     */
    public static class ValidationResult {
        
        private final boolean valid;
        private final String message;
        
        private ValidationResult(boolean valid, String message) {
            this.valid = valid;
            this.message = message;
        }
        
        public static ValidationResult success() {
            return new ValidationResult(true, null);
        }
        
        public static ValidationResult failure(String message) {
            return new ValidationResult(false, message);
        }
        
        public boolean isValid() {
            return valid;
        }
        
        public String getMessage() {
            return message;
        }
    }
}
