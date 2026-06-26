package com.weiransoft.woagent.core.intent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.Map;
import java.util.List;
import java.util.HashMap;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;

/**
 * IntentType 枚举类单元测试
 * 测试意图类型枚举的各种功能
 * 
 * @since 1.0.0
 */
@DisplayName("IntentType 枚举测试")
class IntentTypeTest {
    
    @Test
    @DisplayName("测试从名称获取意图类型")
    void testFromName() {
        // 测试有效名称
        IntentType type = IntentType.fromName("CREATE_TASK");
        assertNotNull(type);
        assertEquals("CREATE_TASK", type.getName());
        assertEquals("创建任务", type.getDescription());
        
        // 测试小写名称
        type = IntentType.fromName("create_task");
        assertNotNull(type);
        assertEquals("CREATE_TASK", type.getName());
        
        // 测试带空格的名称
        type = IntentType.fromName("  CREATE_TASK  ");
        assertNotNull(type);
        assertEquals("CREATE_TASK", type.getName());
        
        // 测试 null 和空字符串
        assertNull(IntentType.fromName(null));
        assertNull(IntentType.fromName(""));
        assertNull(IntentType.fromName("   "));
        
        // 测试无效名称
        assertNull(IntentType.fromName("INVALID_TYPE"));
    }
    
    @Test
    @DisplayName("测试 fromNameOrDefault 方法")
    void testFromNameOrDefault() {
        // 测试有效名称
        IntentType type = IntentType.fromNameOrDefault("CREATE_TASK", IntentType.GENERAL);
        assertEquals(IntentType.CREATE_TASK, type);
        
        // 测试无效名称，返回默认值
        type = IntentType.fromNameOrDefault("INVALID", IntentType.GENERAL);
        assertEquals(IntentType.GENERAL, type);
        
        // 测试 null 名称
        type = IntentType.fromNameOrDefault(null, IntentType.UNKNOWN);
        assertEquals(IntentType.UNKNOWN, type);
    }
    
    @Test
    @DisplayName("测试 isValid 方法")
    void testIsValid() {
        // 测试有效类型
        assertTrue(IntentType.isValid("CREATE_TASK"));
        assertTrue(IntentType.isValid("LIST_TASK"));
        assertTrue(IntentType.isValid("GENERAL"));
        
        // 测试小写
        assertTrue(IntentType.isValid("create_task"));
        
        // 测试无效类型
        assertFalse(IntentType.isValid("INVALID_TYPE"));
        assertFalse(IntentType.isValid(""));
        assertFalse(IntentType.isValid(null));
    }
    
    @Test
    @DisplayName("测试获取所有类型名称")
    void testGetAllNames() {
        List<String> names = IntentType.getAllNames();
        assertNotNull(names);
        assertTrue(names.size() > 0);
        
        // 验证包含常见类型
        assertTrue(names.contains("CREATE_TASK"));
        assertTrue(names.contains("LIST_TASK"));
        assertTrue(names.contains("GENERAL"));
    }
    
    @Test
    @DisplayName("测试需要认证的类型")
    void testGetAuthenticatedTypes() {
        List<IntentType> authTypes = IntentType.getAuthenticatedTypes();
        assertNotNull(authTypes);
        assertTrue(authTypes.size() > 0);
        
        // 验证 CREATE_TASK 需要认证
        assertTrue(authTypes.contains(IntentType.CREATE_TASK));
        
        // 验证 HELP 不需要认证
        assertFalse(IntentType.HELP.requiresAuthentication());
    }
    
    @Test
    @DisplayName("测试公开类型")
    void testGetPublicTypes() {
        List<IntentType> publicTypes = IntentType.getPublicTypes();
        assertNotNull(publicTypes);
        assertTrue(publicTypes.size() > 0);
        
        // 验证 HELP 是公开类型
        assertTrue(publicTypes.contains(IntentType.HELP));
        assertTrue(publicTypes.contains(IntentType.EXIT));
        assertTrue(publicTypes.contains(IntentType.GENERAL));
    }
    
    @Test
    @DisplayName("测试参数支持")
    void testSupportsParameter() {
        // CREATE_TASK 应该支持 title 参数
        assertTrue(IntentType.CREATE_TASK.supportsParameter("title"));
        assertTrue(IntentType.CREATE_TASK.supportsParameter("description"));
        assertTrue(IntentType.CREATE_TASK.supportsParameter("priority"));
        
        // CREATE_TASK 不支持 swarmId 参数
        assertFalse(IntentType.CREATE_TASK.supportsParameter("swarmId"));
        
        // SWARM_CHAT 应该支持 swarmId 和 message 参数
        assertTrue(IntentType.SWARM_CHAT.supportsParameter("swarmId"));
        assertTrue(IntentType.SWARM_CHAT.supportsParameter("message"));
        
        // GENERAL 应该支持 query 参数
        assertTrue(IntentType.GENERAL.supportsParameter("query"));
        
        // EXIT 不支持任何参数
        assertTrue(IntentType.EXIT.getParameters().isEmpty());
    }
    
    @Test
    @DisplayName("测试 toString 方法")
    void testToString() {
        String str = IntentType.CREATE_TASK.toString();
        assertNotNull(str);
        assertTrue(str.contains("CREATE_TASK"));
        assertTrue(str.contains("创建任务"));
    }
}
