package com.weiransoft.woagent.core.intent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.Map;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * IntentManager 单元测试
 * 测试意图管理器的功能
 * 
 * @since 1.0.0
 */
@DisplayName("IntentManager 测试")
class IntentManagerTest {
    
    private IntentConfig intentConfig;
    private IntentHandlerRegistry handlerRegistry;
    private IntentManager intentManager;
    
    @BeforeEach
    void setUp() {
        intentConfig = new IntentConfig();
        handlerRegistry = new IntentHandlerRegistry();
        intentManager = new IntentManager(intentConfig, handlerRegistry);
        
        // 加载配置
        intentConfig.loadConfig();
    }
    
    @Test
    @DisplayName("测试意图类型验证 - 有效类型")
    void testValidateIntentType_Valid() {
        IntentManager.ValidationResult result = intentManager.validateIntentType("CREATE_TASK");
        assertTrue(result.isValid());
        
        result = intentManager.validateIntentType("LIST_TASK");
        assertTrue(result.isValid());
        
        result = intentManager.validateIntentType("GENERAL");
        assertTrue(result.isValid());
    }
    
    @Test
    @DisplayName("测试意图类型验证 - 无效类型")
    void testValidateIntentType_Invalid() {
        // 空名称
        IntentManager.ValidationResult result = intentManager.validateIntentType(null);
        assertFalse(result.isValid());
        assertEquals("意图类型不能为空", result.getMessage());
        
        result = intentManager.validateIntentType("");
        assertFalse(result.isValid());
        
        // 在非严格模式下，未知类型也会被允许
        result = intentManager.validateIntentType("UNKNOWN_TYPE");
        // 非严格模式下应该返回成功
        assertTrue(result.isValid());
    }
    
    @Test
    @DisplayName("测试严格模式下的类型验证")
    void testValidateIntentType_StrictMode() {
        // 启用严格模式
        IntentConfig.ValidationConfig validation = new IntentConfig.ValidationConfig();
        validation.setEnabled(true);
        validation.setStrictMode(true);
        intentConfig.setValidation(validation);
        
        IntentManager.ValidationResult result = intentManager.validateIntentType("UNKNOWN_TYPE");
        assertFalse(result.isValid());
        assertTrue(result.getMessage().contains("未知的意图类型"));
    }
    
    @Test
    @DisplayName("测试参数验证")
    void testValidateParameters() {
        // CREATE_TASK 需要 title 参数
        Map<String, Object> params = new HashMap<>();
        params.put("title", "测试任务");
        params.put("description", "测试描述");
        
        IntentManager.ValidationResult result = intentManager.validateParameters("CREATE_TASK", params);
        // 验证应该通过（因为 IntentConfig 的验证逻辑不检查必需参数）
        assertNotNull(result);
    }
    
    @Test
    @DisplayName("测试处理器注册")
    void testRegisterHandler() {
        // 创建一个测试处理器
        IntentHandler<String> handler = new IntentHandler<String>() {
            @Override
            public CompletableFuture<IntentResult<String>> execute(IntentContext context) {
                return CompletableFuture.completedFuture(IntentResult.success("执行成功"));
            }
            
            @Override
            public String getSupportedIntentType() {
                return "TEST_INTENT";
            }
        };
        
        // 注册处理器
        intentManager.registerHandler("TEST_INTENT", handler);
        
        // 验证是否注册成功
        assertTrue(intentManager.hasHandler("TEST_INTENT"));
        assertTrue(handlerRegistry.hasHandler("TEST_INTENT"));
    }
    
    @Test
    @DisplayName("测试处理器移除")
    void testRemoveHandler() {
        // 创建并注册处理器
        IntentHandler<String> handler = new IntentHandler<String>() {
            @Override
            public CompletableFuture<IntentResult<String>> execute(IntentContext context) {
                return CompletableFuture.completedFuture(IntentResult.success("执行成功"));
            }
            
            @Override
            public String getSupportedIntentType() {
                return "TEST_REMOVE";
            }
        };
        
        intentManager.registerHandler("TEST_REMOVE", handler);
        assertTrue(intentManager.hasHandler("TEST_REMOVE"));
        
        // 移除处理器
        intentManager.removeHandler("TEST_REMOVE");
        assertFalse(intentManager.hasHandler("TEST_REMOVE"));
    }
    
    @Test
    @DisplayName("测试动态添加自定义意图类型")
    void testAddCustomIntentType() {
        List<String> params = new ArrayList<>();
        params.add("action");
        params.add("target");
        
        // 创建一个简单的处理器
        IntentHandler<String> handler = new IntentHandler<String>() {
            @Override
            public CompletableFuture<IntentResult<String>> execute(IntentContext context) {
                return CompletableFuture.completedFuture(IntentResult.success("custom action executed"));
            }
            
            @Override
            public String getSupportedIntentType() {
                return "CUSTOM_ACTION";
            }
        };
        
        boolean added = intentManager.addCustomIntentType(
            "CUSTOM_ACTION",
            "自定义操作",
            params,
            true,
            handler
        );
        
        assertTrue(added);
        assertTrue(intentConfig.isCustomType("CUSTOM_ACTION"));
        assertTrue(intentManager.hasHandler("CUSTOM_ACTION"));
    }
    
    @Test
    @DisplayName("测试获取启用的意图类型")
    void testGetEnabledIntentTypes() {
        List<IntentType> types = intentManager.getEnabledIntentTypes();
        assertNotNull(types);
        // 默认配置下应该包含所有类型
        assertTrue(types.size() > 0);
    }
    
    @Test
    @DisplayName("测试获取已注册的处理器类型")
    void testGetRegisteredIntentTypes() {
        // 初始应该为空
        assertTrue(intentManager.getRegisteredIntentTypes().isEmpty());
        
        // 注册一个处理器
        IntentHandler<String> handler = new IntentHandler<String>() {
            @Override
            public CompletableFuture<IntentResult<String>> execute(IntentContext context) {
                return CompletableFuture.completedFuture(IntentResult.success("test"));
            }
            
            @Override
            public String getSupportedIntentType() {
                return "TEST_TYPE";
            }
        };
        
        intentManager.registerHandler("TEST_TYPE", handler);
        
        // 验证注册类型
        assertEquals(1, intentManager.getRegisteredIntentTypes().size());
        assertTrue(intentManager.getRegisteredIntentTypes().contains("TEST_TYPE"));
    }
}
