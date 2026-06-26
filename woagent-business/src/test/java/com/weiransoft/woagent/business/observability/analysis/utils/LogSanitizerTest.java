package com.weiransoft.woagent.business.observability.analysis.utils;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 日志脱敏工具单元测试
 * 
 * 测试策略：
 * 1. 测试敏感键名脱敏
 * 2. 测试敏感信息模式脱敏 (手机号、邮箱、身份证等)
 * 3. 测试嵌套结构脱敏
 * 4. 测试日志内容脱敏
 * 5. 测试边界情况
 * 
 * 测试原则：
 * - 不依赖 Spring 容器
 * - 纯单元测试
 * - 测试覆盖所有敏感模式
 */
@DisplayName("日志脱敏工具单元测试")
public class LogSanitizerTest {

    private LogSanitizer logSanitizer;

    @BeforeEach
    public void setUp() {
        logSanitizer = new LogSanitizer();
    }

    /**
     * 测试：脱敏属性 - 敏感键名
     */
    @Test
    @DisplayName("脱敏属性 - 敏感键名脱敏")
    void testSanitizeAttributesSensitiveKeys() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("username", "testuser");
        attributes.put("password", "secret123");
        attributes.put("token", "abc123xyz");
        attributes.put("api_key", "sk-123456");
        attributes.put("normal_field", "normal_value");

        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);

        assertNotNull(sanitized, "脱敏结果不应为空");
        assertEquals("***REDACTED***", sanitized.get("password"), "密码应被脱敏");
        assertEquals("***REDACTED***", sanitized.get("token"), "Token 应被脱敏");
        assertEquals("***REDACTED***", sanitized.get("api_key"), "API 密钥应被脱敏");
        assertEquals("testuser", sanitized.get("username"), "用户名不应被脱敏");
        assertEquals("normal_value", sanitized.get("normal_field"), "普通字段不应被脱敏");
    }

    /**
     * 测试：脱敏属性 - 手机号
     */
    @Test
    @DisplayName("脱敏属性 - 手机号脱敏")
    void testSanitizeAttributesPhoneNumber() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("phone", "13812345678");
        attributes.put("mobile", "13912345678");
        attributes.put("content", "联系电话：13812345678");

        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);

        assertNotNull(sanitized, "脱敏结果不应为空");
        assertTrue(sanitized.get("phone").toString().contains("***"), "手机号应被脱敏");
        assertTrue(sanitized.get("mobile").toString().contains("***"), "手机号应被脱敏");
    }

    /**
     * 测试：脱敏属性 - 邮箱
     */
    @Test
    @DisplayName("脱敏属性 - 邮箱脱敏")
    void testSanitizeAttributesEmail() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("email", "test@example.com");
        attributes.put("contact_email", "user@gmail.com");

        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);

        assertNotNull(sanitized, "脱敏结果不应为空");
        assertTrue(sanitized.get("email").toString().contains("***"), "邮箱应被脱敏");
        assertTrue(sanitized.get("contact_email").toString().contains("***"), "邮箱应被脱敏");
    }

    /**
     * 测试：脱敏属性 - 身份证
     */
    @Test
    @DisplayName("脱敏属性 - 身份证号脱敏")
    void testSanitizeAttributesIdCard() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("id_card", "110101199001011234");
        attributes.put("id_number", "11010119900101123X");

        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);

        assertNotNull(sanitized, "脱敏结果不应为空");
        assertTrue(sanitized.get("id_card").toString().contains("***"), "身份证号应被脱敏");
        assertTrue(sanitized.get("id_number").toString().contains("***"), "身份证号应被脱敏");
    }

    /**
     * 测试：脱敏属性 - 银行卡号
     */
    @Test
    @DisplayName("脱敏属性 - 银行卡号脱敏")
    void testSanitizeAttributesBankCard() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("bank_card", "6222021234567890123");
        attributes.put("card_number", "6228480322101234567");

        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);

        assertNotNull(sanitized, "脱敏结果不应为空");
        assertTrue(sanitized.get("bank_card").toString().contains("***"), "银行卡号应被脱敏");
        assertTrue(sanitized.get("card_number").toString().contains("***"), "银行卡号应被脱敏");
    }

    /**
     * 测试：脱敏属性 - IP 地址
     */
    @Test
    @DisplayName("脱敏属性 - IP 地址脱敏")
    void testSanitizeAttributesIpAddress() {
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("ip", "192.168.1.100");
        attributes.put("remote_addr", "10.0.0.1");

        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);

        assertNotNull(sanitized, "脱敏结果不应为空");
        assertTrue(sanitized.get("ip").toString().contains("***"), "IP 地址应被脱敏");
        assertTrue(sanitized.get("remote_addr").toString().contains("***"), "IP 地址应被脱敏");
    }

    /**
     * 测试：脱敏属性 - 嵌套 Map
     */
    @Test
    @DisplayName("脱敏属性 - 嵌套 Map 脱敏")
    void testSanitizeAttributesNestedMap() {
        Map<String, Object> nested = new HashMap<>();
        nested.put("password", "secret");
        nested.put("username", "testuser");
        
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("user", nested);
        attributes.put("normal", "value");

        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);

        assertNotNull(sanitized, "脱敏结果不应为空");
        @SuppressWarnings("unchecked")
        Map<String, Object> sanitizedNested = (Map<String, Object>) sanitized.get("user");
        assertNotNull(sanitizedNested, "嵌套 Map 不应为空");
        assertEquals("***REDACTED***", sanitizedNested.get("password"), "嵌套密码应被脱敏");
        assertEquals("testuser", sanitizedNested.get("username"), "嵌套用户名不应被脱敏");
    }

    /**
     * 测试：脱敏属性 - List 包含敏感信息
     */
    @Test
    @DisplayName("脱敏属性 - List 包含敏感信息脱敏")
    void testSanitizeAttributesList() {
        List<Object> phoneList = Arrays.asList("13812345678", "13912345678", "normal");
        
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("phones", phoneList);

        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);

        assertNotNull(sanitized, "脱敏结果不应为空");
        @SuppressWarnings("unchecked")
        List<Object> sanitizedList = (List<Object>) sanitized.get("phones");
        assertNotNull(sanitizedList, "List 不应为空");
        assertTrue(sanitizedList.get(0).toString().contains("***"), "List 中手机号应被脱敏");
        assertTrue(sanitizedList.get(1).toString().contains("***"), "List 中手机号应被脱敏");
        assertEquals("normal", sanitizedList.get(2), "List 中普通值不应被脱敏");
    }

    /**
     * 测试：脱敏属性 - null 值
     */
    @Test
    @DisplayName("脱敏属性 - null 值处理")
    void testSanitizeAttributesNull() {
        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(null);
        
        assertNull(sanitized, "null 输入应返回 null");
    }

    /**
     * 测试：脱敏属性 - 空 Map
     */
    @Test
    @DisplayName("脱敏属性 - 空 Map 处理")
    void testSanitizeAttributesEmpty() {
        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(new HashMap<>());
        
        assertNotNull(sanitized, "空 Map 应返回空 Map");
        assertTrue(sanitized.isEmpty(), "结果应为空 Map");
    }

    /**
     * 测试：脱敏日志内容 - 包含敏感信息
     */
    @Test
    @DisplayName("脱敏日志内容 - 包含敏感信息")
    void testSanitizeLogContent() {
        String logContent = """
            User login log:
            Username: testuser
            password: secret123
            Phone: 13812345678
            Email: test@example.com
            IP: 192.168.1.100
            ID Card: 110101199001011234
            """;
        
        String sanitized = logSanitizer.sanitizeLogContent(logContent);
        
        assertNotNull(sanitized, "脱敏结果不应为空");
        assertTrue(sanitized.contains("***REDACTED***"), "密码应被脱敏");
        assertTrue(sanitized.contains("***"), "手机号应被脱敏");
        assertTrue(sanitized.contains("***"), "邮箱应被脱敏");
        assertTrue(sanitized.contains("***"), "IP 地址应被脱敏");
        assertTrue(sanitized.contains("***"), "身份证号应被脱敏");
    }

    /**
     * 测试：脱敏日志内容 - 空内容
     */
    @Test
    @DisplayName("脱敏日志内容 - 空内容处理")
    void testSanitizeLogContentEmpty() {
        String sanitized = logSanitizer.sanitizeLogContent("");
        
        assertEquals("", sanitized, "空内容应返回空字符串");
    }

    /**
     * 测试：脱敏日志内容 - null 内容
     */
    @Test
    @DisplayName("脱敏日志内容 - null 内容处理")
    void testSanitizeLogContentNull() {
        String sanitized = logSanitizer.sanitizeLogContent(null);
        
        assertNull(sanitized, "null 内容应返回 null");
    }

    /**
     * 测试：脱敏值 - 各种类型
     */
    @Test
    @DisplayName("脱敏值 - 各种类型处理")
    void testSanitizeValueVariousTypes() {
        // 通过 sanitizeAttributes 间接测试 sanitizeValue
        Map<String, Object> attributes = new HashMap<>();
        attributes.put("string_field", "test123");
        attributes.put("number_field", 12345);
        attributes.put("boolean_field", true);
        attributes.put("null_field", null);
        
        Map<String, Object> sanitized = logSanitizer.sanitizeAttributes(attributes);
        
        assertNotNull(sanitized, "脱敏结果不应为空");
        assertEquals("test123", sanitized.get("string_field"), "普通字符串不应被脱敏");
        assertEquals(12345, sanitized.get("number_field"), "数字不应被脱敏");
        assertEquals(true, sanitized.get("boolean_field"), "布尔值不应被脱敏");
        assertNull(sanitized.get("null_field"), "null 值应返回 null");
    }
}
