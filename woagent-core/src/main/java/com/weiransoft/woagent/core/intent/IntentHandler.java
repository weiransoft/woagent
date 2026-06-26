package com.weiransoft.woagent.core.intent;

import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * 意图处理器接口
 * 定义意图执行的标准接口，所有意图处理器都需要实现此接口
 * 
 * 意图处理器负责：
 * 1. 解析意图参数
 * 2. 执行业务逻辑
 * 3. 返回执行结果
 * 
 * @param <T> 返回值类型
 * 
 * @since 1.0.0
 */
public interface IntentHandler<T> {
    
    /**
     * 执行意图
     * 
     * @param context 意图执行上下文，包含参数、用户信息等
     * @return 执行结果的 CompletableFuture
     */
    CompletableFuture<IntentResult<T>> execute(IntentContext context);
    
    /**
     * 获取处理器支持的意图类型名称
     * 
     * @return 意图类型名称
     */
    String getSupportedIntentType();
    
    /**
     * 获取处理器描述
     * 
     * @return 处理器描述
     */
    default String getDescription() {
        return "意图处理器：" + getSupportedIntentType();
    }
    
    /**
     * 验证参数
     * 默认实现返回成功，子类可以重写此方法进行具体验证
     * 
     * @param parameters 参数 Map
     * @return 验证结果
     */
    default ValidationResult validateParameters(Map<String, Object> parameters) {
        return ValidationResult.success();
    }
    
    /**
     * 意图执行上下文
     * 封装意图执行所需的所有信息
     */
    class IntentContext {
        
        /** 意图类型 */
        private final String intentType;
        
        /** 执行参数 */
        private final Map<String, Object> parameters;
        
        /** 用户 ID */
        private String userId;
        
        /** 会话 ID */
        private String sessionId;
        
        /** 附加上下文信息 */
        private Map<String, Object> additionalContext;
        
        /**
         * 构造函数
         * 
         * @param intentType 意图类型
         * @param parameters 参数
         */
        public IntentContext(String intentType, Map<String, Object> parameters) {
            this.intentType = intentType;
            this.parameters = parameters;
        }
        
        /**
         * 获取意图类型
         * 
         * @return 意图类型
         */
        public String getIntentType() {
            return intentType;
        }
        
        /**
         * 获取所有参数
         * 
         * @return 参数 Map
         */
        public Map<String, Object> getParameters() {
            return parameters;
        }
        
        /**
         * 获取指定参数
         * 
         * @param key 参数名
         * @return 参数值
         */
        public Object getParameter(String key) {
            return parameters != null ? parameters.get(key) : null;
        }
        
        /**
         * 获取字符串参数
         * 
         * @param key 参数名
         * @return 字符串参数值
         */
        public String getStringParameter(String key) {
            Object value = getParameter(key);
            return value != null ? value.toString() : null;
        }
        
        /**
         * 获取整数参数
         * 
         * @param key 参数名
         * @return 整数参数值
         */
        public Integer getIntegerParameter(String key) {
            Object value = getParameter(key);
            if (value instanceof Number) {
                return ((Number) value).intValue();
            }
            try {
                return value != null ? Integer.parseInt(value.toString()) : null;
            } catch (NumberFormatException e) {
                return null;
            }
        }
        
        /**
         * 获取布尔参数
         * 
         * @param key 参数名
         * @return 布尔参数值
         */
        public Boolean getBooleanParameter(String key) {
            Object value = getParameter(key);
            if (value instanceof Boolean) {
                return (Boolean) value;
            }
            return value != null ? Boolean.parseBoolean(value.toString()) : null;
        }
        
        public String getUserId() {
            return userId;
        }
        
        public void setUserId(String userId) {
            this.userId = userId;
        }
        
        public String getSessionId() {
            return sessionId;
        }
        
        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }
        
        public Map<String, Object> getAdditionalContext() {
            return additionalContext;
        }
        
        public void setAdditionalContext(Map<String, Object> additionalContext) {
            this.additionalContext = additionalContext;
        }
        
        /**
         * 添加附加上下文
         * 
         * @param key 键
         * @param value 值
         */
        public void addContext(String key, Object value) {
            if (additionalContext == null) {
                additionalContext = new java.util.HashMap<>();
            }
            additionalContext.put(key, value);
        }
    }
    
    /**
     * 意图执行结果
     * 
     * @param <T> 结果类型
     */
    class IntentResult<T> {
        
        /** 是否成功 */
        private final boolean success;
        
        /** 结果数据 */
        private final T data;
        
        /** 错误消息 */
        private final String errorMessage;
        
        /** 执行时间（毫秒） */
        private final long executionTimeMs;
        
        /**
         * 构造函数
         * 
         * @param success 是否成功
         * @param data 结果数据
         * @param errorMessage 错误消息
         * @param executionTimeMs 执行时间
         */
        public IntentResult(boolean success, T data, String errorMessage, long executionTimeMs) {
            this.success = success;
            this.data = data;
            this.errorMessage = errorMessage;
            this.executionTimeMs = executionTimeMs;
        }
        
        /**
         * 创建成功结果
         * 
         * @param <T> 结果类型
         * @param data 结果数据
         * @return 成功结果
         */
        public static <T> IntentResult<T> success(T data) {
            return new IntentResult<>(true, data, null, 0);
        }
        
        /**
         * 创建成功结果（带执行时间）
         * 
         * @param <T> 结果类型
         * @param data 结果数据
         * @param executionTimeMs 执行时间
         * @return 成功结果
         */
        public static <T> IntentResult<T> success(T data, long executionTimeMs) {
            return new IntentResult<>(true, data, null, executionTimeMs);
        }
        
        /**
         * 创建失败结果
         * 
         * @param <T> 结果类型
         * @param errorMessage 错误消息
         * @return 失败结果
         */
        public static <T> IntentResult<T> failure(String errorMessage) {
            return new IntentResult<>(false, null, errorMessage, 0);
        }
        
        /**
         * 创建失败结果（带执行时间）
         * 
         * @param <T> 结果类型
         * @param errorMessage 错误消息
         * @param executionTimeMs 执行时间
         * @return 失败结果
         */
        public static <T> IntentResult<T> failure(String errorMessage, long executionTimeMs) {
            return new IntentResult<>(false, null, errorMessage, executionTimeMs);
        }
        
        public boolean isSuccess() {
            return success;
        }
        
        public T getData() {
            return data;
        }
        
        public String getErrorMessage() {
            return errorMessage;
        }
        
        public long getExecutionTimeMs() {
            return executionTimeMs;
        }
        
        @Override
        public String toString() {
            if (success) {
                return "IntentResult{success=true, data=" + data + "}";
            } else {
                return "IntentResult{success=false, error=" + errorMessage + "}";
            }
        }
    }
    
    /**
     * 验证结果
     */
    class ValidationResult {
        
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
