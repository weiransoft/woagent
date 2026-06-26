package com.weiransoft.woagent.core.intent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 意图处理器注册表
 * 管理所有已注册的意图处理器，支持动态注册和移除
 * 
 * @since 1.0.0
 */
@Component
public class IntentHandlerRegistry {
    
    private static final Logger log = LoggerFactory.getLogger(IntentHandlerRegistry.class);
    
    /**
     * 已注册的处理器
     * Key: 意图类型名称
     * Value: 意图处理器
     */
    private final Map<String, IntentHandler<?>> handlers = new ConcurrentHashMap<>();
    
    /**
     * 注册意图处理器
     * 
     * @param handler 处理器实例
     * @return 被替换的旧处理器，如果没有则返回 null
     */
    @SuppressWarnings("unchecked")
    public <T> IntentHandler<T> register(IntentHandler<T> handler) {
        if (handler == null) {
            throw new IllegalArgumentException("Handler cannot be null");
        }
        
        String intentType = handler.getSupportedIntentType();
        if (intentType == null || intentType.trim().isEmpty()) {
            throw new IllegalArgumentException("Handler must specify supported intent type");
        }
        
        log.info("Registering intent handler for: {}", intentType);
        return (IntentHandler<T>) handlers.put(intentType.toUpperCase(), handler);
    }
    
    /**
     * 注册意图处理器（指定类型名称）
     * 
     * @param intentType 意图类型名称
     * @param handler 处理器实例
     * @return 被替换的旧处理器，如果没有则返回 null
     */
    @SuppressWarnings("unchecked")
    public <T> IntentHandler<T> register(String intentType, IntentHandler<T> handler) {
        if (intentType == null || handler == null) {
            throw new IllegalArgumentException("Intent type and handler cannot be null");
        }
        
        log.info("Registering intent handler for: {}", intentType);
        return (IntentHandler<T>) handlers.put(intentType.toUpperCase(), handler);
    }
    
    /**
     * 获取意图处理器
     * 
     * @param intentType 意图类型名称
     * @return 处理器实例，如果不存在则返回 null
     */
    @SuppressWarnings("unchecked")
    public <T> IntentHandler<T> getHandler(String intentType) {
        if (intentType == null || intentType.trim().isEmpty()) {
            return null;
        }
        return (IntentHandler<T>) handlers.get(intentType.toUpperCase());
    }
    
    /**
     * 检查是否有注册的处理器
     * 
     * @param intentType 意图类型名称
     * @return 是否已注册
     */
    public boolean hasHandler(String intentType) {
        if (intentType == null || intentType.trim().isEmpty()) {
            return false;
        }
        return handlers.containsKey(intentType.toUpperCase());
    }
    
    /**
     * 移除意图处理器
     * 
     * @param intentType 意图类型名称
     * @return 被移除的处理器，如果不存在则返回 null
     */
    @SuppressWarnings("unchecked")
    public <T> IntentHandler<T> removeHandler(String intentType) {
        if (intentType == null || intentType.trim().isEmpty()) {
            return null;
        }
        
        IntentHandler<T> removed = (IntentHandler<T>) handlers.remove(intentType.toUpperCase());
        if (removed != null) {
            log.info("Removed intent handler for: {}", intentType);
        }
        return removed;
    }
    
    /**
     * 获取所有已注册的意图类型
     * 
     * @return 类型名称集合
     */
    public Set<String> getRegisteredIntentTypes() {
        return Collections.unmodifiableSet(handlers.keySet());
    }
    
    /**
     * 获取所有已注册的处理器
     * 
     * @return 处理器 Map
     */
    public Map<String, IntentHandler<?>> getAllHandlers() {
        return Collections.unmodifiableMap(handlers);
    }
    
    /**
     * 清空所有注册的处理器
     */
    public void clear() {
        log.info("Clearing all registered intent handlers");
        handlers.clear();
    }
    
    /**
     * 获取已注册的处理器数量
     * 
     * @return 处理器数量
     */
    public int size() {
        return handlers.size();
    }
    
    /**
     * 检查是否为空
     * 
     * @return 是否为空
     */
    public boolean isEmpty() {
        return handlers.isEmpty();
    }
}
