package com.weiransoft.woagent.common.constants;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MessageConstants 消息键常量类单元测试
 * 
 * 验证内容：
 * 1. 所有常量值不为空
 * 2. 所有常量值遵循命名规范（点号分隔的小写字母）
 * 3. 所有常量值唯一，无重复
 * 4. 常量类不可实例化
 * 5. 所有常量字段都是 public static final String 类型
 * 
 * @author woagent
 */
class MessageConstantsTest {

    /**
     * 测试常量类不可实例化
     * 验证私有构造器抛出 UnsupportedOperationException
     * 注意：通过反射调用构造器时，原始异常会被包装为 InvocationTargetException
     */
    @Test
    @DisplayName("验证常量类不可实例化")
    void testCannotInstantiate() {
        // 通过反射调用构造器，检查 InvocationTargetException 的 cause 是否为 UnsupportedOperationException
        java.lang.reflect.InvocationTargetException exception = assertThrows(
            java.lang.reflect.InvocationTargetException.class,
            () -> {
                java.lang.reflect.Constructor<MessageConstants> constructor = 
                    MessageConstants.class.getDeclaredConstructor();
                constructor.setAccessible(true);
                constructor.newInstance();
            }
        );
        // 验证原始异常是 UnsupportedOperationException，消息为"常量类不允许实例化"
        assertTrue(exception.getCause() instanceof UnsupportedOperationException,
            "原始异常应为 UnsupportedOperationException");
        assertEquals("常量类不允许实例化", exception.getCause().getMessage());
    }

    /**
     * 测试所有常量值不为空
     * 通过反射获取所有 public static final String 字段，验证值不为 null 或空字符串
     */
    @Test
    @DisplayName("验证所有常量值不为空")
    void testAllConstantsNotNullOrEmpty() throws IllegalAccessException {
        Field[] fields = MessageConstants.class.getDeclaredFields();
        for (Field field : fields) {
            // 只检查 public static final String 类型的字段
            if (Modifier.isPublic(field.getModifiers()) 
                && Modifier.isStatic(field.getModifiers()) 
                && Modifier.isFinal(field.getModifiers())
                && field.getType() == String.class) {
                
                String value = (String) field.get(null);
                assertNotNull(value, "常量 " + field.getName() + " 的值不应为 null");
                assertFalse(value.isEmpty(), "常量 " + field.getName() + " 的值不应为空字符串");
            }
        }
    }

    /**
     * 测试所有常量值唯一（无重复）
     * 收集所有常量值放入 Set，验证 Set 大小与常量总数一致
     */
    @Test
    @DisplayName("验证所有常量值唯一无重复")
    void testAllConstantValuesUnique() throws IllegalAccessException {
        Field[] fields = MessageConstants.class.getDeclaredFields();
        Set<String> values = new HashSet<>();
        int constantCount = 0;

        for (Field field : fields) {
            if (Modifier.isPublic(field.getModifiers()) 
                && Modifier.isStatic(field.getModifiers()) 
                && Modifier.isFinal(field.getModifiers())
                && field.getType() == String.class) {
                
                String value = (String) field.get(null);
                values.add(value);
                constantCount++;
            }
        }

        assertEquals(constantCount, values.size(), 
            "存在重复的常量值，请检查 MessageConstants 定义");
    }

    /**
     * 测试常量值遵循命名规范
     * 验证所有常量值符合点号分隔的小写字母格式（如 "common.success"）
     */
    @Test
    @DisplayName("验证常量值遵循点号分隔命名规范")
    void testConstantValuesFollowNamingConvention() throws IllegalAccessException {
        Field[] fields = MessageConstants.class.getDeclaredFields();
        for (Field field : fields) {
            if (Modifier.isPublic(field.getModifiers()) 
                && Modifier.isStatic(field.getModifiers()) 
                && Modifier.isFinal(field.getModifiers())
                && field.getType() == String.class) {
                
                String value = (String) field.get(null);
                // 验证格式：小写字母和点号组成，至少包含一个点号
                assertTrue(value.matches("^[a-z]+(\\.[a-z_]+)+$"),
                    "常量 " + field.getName() + " 的值 \"" + value + "\" 不符合命名规范（点号分隔的小写字母）");
            }
        }
    }

    /**
     * 测试关键消息键常量存在
     * 验证核心业务消息键常量已正确定义
     */
    @Test
    @DisplayName("验证核心消息键常量存在")
    void testKeyConstantsExist() {
        // 通用消息
        assertEquals("common.success", MessageConstants.COMMON_SUCCESS);
        assertEquals("common.error", MessageConstants.COMMON_ERROR);
        assertEquals("common.not_found", MessageConstants.COMMON_NOT_FOUND);
        assertEquals("common.unauthorized", MessageConstants.COMMON_UNAUTHORIZED);
        assertEquals("common.internal_error", MessageConstants.COMMON_INTERNAL_ERROR);

        // 认证消息
        assertEquals("auth.login_success", MessageConstants.AUTH_LOGIN_SUCCESS);
        assertEquals("auth.login_failed", MessageConstants.AUTH_LOGIN_FAILED);
        assertEquals("auth.token_invalid", MessageConstants.AUTH_TOKEN_INVALID);

        // 智能体消息
        assertEquals("agent.created", MessageConstants.AGENT_CREATED);
        assertEquals("agent.not_found", MessageConstants.AGENT_NOT_FOUND);
        assertEquals("agent.deleted", MessageConstants.AGENT_DELETED);

        // 协作组消息
        assertEquals("swarm.created", MessageConstants.SWARM_CREATED);
        assertEquals("swarm.not_found", MessageConstants.SWARM_NOT_FOUND);

        // 任务消息
        assertEquals("task.created", MessageConstants.TASK_CREATED);
        assertEquals("task.not_found", MessageConstants.TASK_NOT_FOUND);

        // 工作流消息
        assertEquals("workflow.created", MessageConstants.WORKFLOW_CREATED);
        assertEquals("workflow.not_found", MessageConstants.WORKFLOW_NOT_FOUND);

        // 审批消息
        assertEquals("approval.created", MessageConstants.APPROVAL_CREATED);
        assertEquals("approval.not_found", MessageConstants.APPROVAL_NOT_FOUND);

        // 工具消息
        assertEquals("tool.execution_success", MessageConstants.TOOL_EXECUTION_SUCCESS);
        assertEquals("tool.execution_failed", MessageConstants.TOOL_EXECUTION_FAILED);

        // 记忆消息
        assertEquals("memory.saved", MessageConstants.MEMORY_SAVED);
        assertEquals("memory.not_found", MessageConstants.MEMORY_NOT_FOUND);

        // 数据库消息
        assertEquals("database.error", MessageConstants.DATABASE_ERROR);

        // LLM 消息
        assertEquals("llm.service_error", MessageConstants.LLM_SERVICE_ERROR);

        // 系统消息
        assertEquals("system.health_ok", MessageConstants.SYSTEM_HEALTH_OK);
        assertEquals("system.maintenance", MessageConstants.SYSTEM_MAINTENANCE);

        // 验证消息
        assertEquals("validation.not_null", MessageConstants.VALIDATION_NOT_NULL);
        assertEquals("validation.email", MessageConstants.VALIDATION_EMAIL);

        // 配置消息
        assertEquals("config.saved", MessageConstants.CONFIG_SAVED);
        assertEquals("config.not_found", MessageConstants.CONFIG_NOT_FOUND);
    }
}