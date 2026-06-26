package com.weiransoft.woagent.core.intent;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 意图配置类
 * 支持从配置文件加载意图类型配置，并管理自定义意图类型
 * 
 * 配置示例：
 * ```yaml
 * woagent:
 *   intent:
 *     enabled-types:
 *       - CREATE_TASK
 *       - LIST_TASK
 *       - CREATE_SWARM
 *     custom-types:
 *       - name: CUSTOM_ACTION
 *         description: 自定义操作
 *         parameters: [action, target]
 *         requires-authentication: true
 *     validation:
 *       enabled: true
 *       strict-mode: false
 * ```
 * 
 * @since 1.0.0
 */
@Component
@ConfigurationProperties(prefix = "woagent.intent")
public class IntentConfig {
    
    private static final Logger log = LoggerFactory.getLogger(IntentConfig.class);
    
    /**
     * 启用的意图类型列表
     * 如果为空，则启用所有内置类型
     */
    private List<String> enabledTypes = new ArrayList<>();
    
    /**
     * 自定义意图类型配置
     */
    private List<CustomIntentConfig> customTypes = new ArrayList<>();
    
    /**
     * 验证配置
     */
    private ValidationConfig validation = new ValidationConfig();
    
    /**
     * 已注册的自定义意图类型缓存
     */
    // 使用 ConcurrentHashMap.newKeySet() 以避免 null 值 NPE
    private final Set<String> customTypeNames = ConcurrentHashMap.newKeySet();
    
    /**
     * 意图处理器注册表
     */
    private final Map<String, IntentHandler> intentHandlers = new ConcurrentHashMap<>();
    
    /**
     * 配置是否已加载
     */
    private boolean configLoaded = false;
    
    public IntentConfig() {
        log.info("IntentConfig initialized");
    }
    
    /**
     * 加载配置
     * 在 Spring 容器初始化完成后调用
     */
    public void loadConfig() {
        log.info("Loading intent configuration...");
        
        // 注册自定义意图类型
        if (customTypes != null && !customTypes.isEmpty()) {
            for (CustomIntentConfig customConfig : customTypes) {
                try {
                    registerCustomIntentType(customConfig);
                    log.info("Registered custom intent type: {}", customConfig.getName());
                } catch (Exception e) {
                    log.error("Failed to register custom intent type: {}", customConfig.getName(), e);
                }
            }
        }
        
        // 验证启用的类型
        validateEnabledTypes();
        
        configLoaded = true;
        log.info("Intent configuration loaded. Enabled types: {}", getEnabledTypeNames());
    }
    
    /**
     * 注册自定义意图类型
     * 
     * @param config 自定义意图配置
     */
    private void registerCustomIntentType(CustomIntentConfig config) {
        // 这里可以扩展为动态创建枚举或其他方式
        // 目前先缓存配置信息
        String name = config.getName();
        if (name == null || name.trim().isEmpty()) {
            log.warn("Cannot register custom intent type with empty name");
            return;
        }
        customTypeNames.add(name.toUpperCase());

    }
    
    /**
     * 验证启用的类型列表
     */
    private void validateEnabledTypes() {
        if (enabledTypes == null || enabledTypes.isEmpty()) {
            log.info("No enabled types configured, all built-in types will be enabled");
            return;
        }
        
        List<String> invalidTypes = new ArrayList<>();
        for (String typeName : enabledTypes) {
            // 检查是否是有效的内置类型或自定义类型
            if (!IntentType.isValid(typeName) && !isCustomType(typeName)) {
                invalidTypes.add(typeName);
            }
        }
        
        if (!invalidTypes.isEmpty() && validation.isEnabled()) {
            log.warn("Invalid intent types configured: {}. They will be ignored.", invalidTypes);
            enabledTypes.removeAll(invalidTypes);
        }
    }
    
    /**
     * 判断是否是自定义类型
     * 
     * @param typeName 类型名称
     * @return 是否是自定义类型
     */
    public boolean isCustomType(String typeName) {
        return customTypeNames.contains(typeName.toUpperCase());
    }
    
    /**
     * 检查意图类型是否启用
     * 
     * @param typeName 类型名称
     * @return 是否启用
     */
    public boolean isTypeEnabled(String typeName) {
        // 如果没有配置启用列表，则所有类型都启用
        if (enabledTypes == null || enabledTypes.isEmpty()) {
            return true;
        }
        
        // 检查是否在启用列表中
        return enabledTypes.contains(typeName.toUpperCase());
    }
    
    /**
     * 获取所有启用的意图类型
     * 
     * @return 启用的意图类型列表
     */
    public List<IntentType> getEnabledIntentTypes() {
        if (enabledTypes == null || enabledTypes.isEmpty()) {
            // 返回所有内置类型
            List<IntentType> allTypes = new ArrayList<>();
            Collections.addAll(allTypes, IntentType.values());
            return allTypes;
        }
        
        List<IntentType> types = new ArrayList<>();
        for (String typeName : enabledTypes) {
            IntentType type = IntentType.fromName(typeName);
            if (type != null) {
                types.add(type);
            }
        }
        
        return types;
    }
    
    /**
     * 获取启用的意图类型名称列表
     * 
     * @return 类型名称列表
     */
    public List<String> getEnabledTypeNames() {
        if (enabledTypes == null || enabledTypes.isEmpty()) {
            return IntentType.getAllNames();
        }
        return new ArrayList<>(enabledTypes);
    }
    
    /**
     * 验证意图参数
     * 
     * @param typeName 意图类型名称
     * @param parameters 参数 Map
     * @return 验证结果
     */
    public ValidationResult validateParameters(String typeName, Map<String, Object> parameters) {
        if (!validation.isEnabled()) {
            return ValidationResult.success();
        }
        
        IntentType type = IntentType.fromName(typeName);
        if (type == null) {
            if (validation.isStrictMode()) {
                return ValidationResult.failure("未知的意图类型：" + typeName);
            }
            return ValidationResult.success();
        }
        
        // 检查必需参数
        List<String> missingParams = new ArrayList<>();
        for (String paramName : type.getParameters()) {
            if (!parameters.containsKey(paramName)) {
                missingParams.add(paramName);
            }
        }
        
        if (!missingParams.isEmpty()) {
            return ValidationResult.failure("缺少必需参数：" + String.join(", ", missingParams));
        }
        
        return ValidationResult.success();
    }
    
    /**
     * 注册意图处理器
     * 
     * @param typeName 意图类型名称
     * @param handler 意图处理器
     */
    public void registerHandler(String typeName, IntentHandler handler) {
        if (typeName == null || handler == null) {
            throw new IllegalArgumentException("Type name and handler cannot be null");
        }
        
        intentHandlers.put(typeName.toUpperCase(), handler);
        log.info("Registered intent handler for: {}", typeName);
    }
    
    /**
     * 获取意图处理器
     * 
     * @param typeName 意图类型名称
     * @return 意图处理器，如果不存在则返回 null
     */
    public IntentHandler getHandler(String typeName) {
        return intentHandlers.get(typeName.toUpperCase());
    }
    
    /**
     * 检查是否有注册的处理器
     * 
     * @param typeName 意图类型名称
     * @return 是否有注册的处理器
     */
    public boolean hasHandler(String typeName) {
        return intentHandlers.containsKey(typeName.toUpperCase());
    }
    
    /**
     * 获取所有已注册处理器的意图类型
     * 
     * @return 类型名称集合
     */
    public Set<String> getRegisteredHandlerTypes() {
        return Collections.unmodifiableSet(intentHandlers.keySet());
    }
    
    /**
     * 移除意图处理器
     * 
     * @param typeName 意图类型名称
     * @return 被移除的处理器，如果不存在则返回 null
     */
    public IntentHandler removeHandler(String typeName) {
        IntentHandler removed = intentHandlers.remove(typeName.toUpperCase());
        if (removed != null) {
            log.info("Removed intent handler for: {}", typeName);
        }
        return removed;
    }
    
    /**
     * 动态添加自定义意图类型
     * 
     * @param name 类型名称
     * @param description 类型描述
     * @param parameters 参数列表
     * @param requiresAuth 是否需要认证
     * @return 是否添加成功
     */
    public boolean addCustomIntentType(String name, String description, 
                                       List<String> parameters, boolean requiresAuth) {
        if (name == null || name.trim().isEmpty()) {
            log.warn("Cannot add custom intent type with empty name");
            return false;
        }
        
        String upperName = name.trim().toUpperCase();
        
        // 检查是否已存在
        if (IntentType.isValid(upperName) || isCustomType(upperName)) {
            log.warn("Intent type {} already exists", upperName);
            return false;
        }
        
        CustomIntentConfig config = new CustomIntentConfig();
        config.setName(upperName);
        config.setDescription(description != null ? description : "自定义意图");
        config.setParameters(parameters != null ? parameters : new ArrayList<>());
        config.setRequiresAuthentication(requiresAuth);
        
        registerCustomIntentType(config);
        customTypes.add(config);
        
        log.info("Added custom intent type: {}", upperName);
        return true;
    }
    
    // ==================== Getters and Setters ====================
    
    public List<String> getEnabledTypes() {
        return enabledTypes;
    }
    
    public void setEnabledTypes(List<String> enabledTypes) {
        this.enabledTypes = enabledTypes;
    }
    
    public List<CustomIntentConfig> getCustomTypes() {
        return customTypes;
    }
    
    public void setCustomTypes(List<CustomIntentConfig> customTypes) {
        this.customTypes = customTypes;
    }
    
    public ValidationConfig getValidation() {
        return validation;
    }
    
    public void setValidation(ValidationConfig validation) {
        this.validation = validation;
    }
    
    public boolean isConfigLoaded() {
        return configLoaded;
    }
    
    public boolean isEnabled() {
        return validation.isEnabled();
    }
    
    public boolean isStrictMode() {
        return validation.isStrictMode();
    }
    
    /**
     * 自定义意图类型配置
     */
    public static class CustomIntentConfig {
        
        /** 类型名称 */
        private String name;
        
        /** 类型描述 */
        private String description = "自定义意图";
        
        /** 参数列表 */
        private List<String> parameters = new ArrayList<>();
        
        /** 是否需要认证 */
        private boolean requiresAuthentication = true;
        
        public String getName() {
            return name;
        }
        
        public void setName(String name) {
            this.name = name;
        }
        
        public String getDescription() {
            return description;
        }
        
        public void setDescription(String description) {
            this.description = description;
        }
        
        public List<String> getParameters() {
            return parameters;
        }
        
        public void setParameters(List<String> parameters) {
            this.parameters = parameters;
        }
        
        public boolean isRequiresAuthentication() {
            return requiresAuthentication;
        }
        
        public void setRequiresAuthentication(boolean requiresAuthentication) {
            this.requiresAuthentication = requiresAuthentication;
        }
    }
    
    /**
     * 验证配置
     */
    public static class ValidationConfig {
        
        /** 是否启用验证 */
        private boolean enabled = true;
        
        /** 严格模式：是否拒绝未知类型 */
        private boolean strictMode = false;
        
        public boolean isEnabled() {
            return enabled;
        }
        
        public void setEnabled(boolean enabled) {
            this.enabled = enabled;
        }
        
        public boolean isStrictMode() {
            return strictMode;
        }
        
        public void setStrictMode(boolean strictMode) {
            this.strictMode = strictMode;
        }
    }
    
    /**
     * 验证结果
     */
    public static class ValidationResult {
        
        private final boolean success;
        private final String message;
        
        private ValidationResult(boolean success, String message) {
            this.success = success;
            this.message = message;
        }
        
        public static ValidationResult success() {
            return new ValidationResult(true, null);
        }
        
        public static ValidationResult failure(String message) {
            return new ValidationResult(false, message);
        }
        
        public boolean isSuccess() {
            return success;
        }
        
        public String getMessage() {
            return message;
        }
    }
}
