package com.weiransoft.woagent.business.observability.analysis.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 日志脱敏工具类
 * 用于敏感信息的过滤和脱敏
 */
@Component
public class LogSanitizer {

    private static final Logger log = LoggerFactory.getLogger(LogSanitizer.class);

    /**
     * 敏感键名模式
     */
    private static final Set<String> SENSITIVE_KEY_PATTERNS = new HashSet<>(Arrays.asList(
        "password", "passwd", "pwd", "secret", "token", "api_key", "apikey",
        "access_token", "refresh_token", "auth", "authorization", "credential",
        "private_key", "certificate", "session", "cookie", "jwt",
        "银行卡", "身份证", "手机号", "邮箱", "address"
    ));

    /**
     * 敏感信息正则表达式
     */
    private static final List<Pattern> SENSITIVE_PATTERNS = Arrays.asList(
        // 手机号
        Pattern.compile("(1[3-9]\\d{9})"),
        // 邮箱
        Pattern.compile("([a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,})"),
        // 身份证 (简化)
        Pattern.compile("(\\d{17}[\\dXx]|\\d{14}[\\dXx])"),
        // 银行卡号 (简化)
        Pattern.compile("(\\d{16,19})"),
        // IP 地址
        Pattern.compile("(\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3})")
    );

    /**
     * 脱敏掩码
     */
    private static final String MASK = "***REDACTED***";

    /**
     * 脱敏属性
     * 
     * @param attributes 原始属性
     * @return 脱敏后的属性
     */
    public Map<String, Object> sanitizeAttributes(Map<String, Object> attributes) {
        if (attributes == null || attributes.isEmpty()) {
            return attributes;
        }
        
        Map<String, Object> sanitized = new HashMap<>();
        attributes.forEach((key, value) -> {
            if (isSensitiveKey(key)) {
                log.debug("检测到敏感键：{}, 进行脱敏处理", key);
                sanitized.put(key, MASK);
            } else {
                sanitized.put(key, sanitizeValue(value));
            }
        });
        
        return sanitized;
    }

    /**
     * 脱敏值
     * 
     * @param value 原始值
     * @return 脱敏后的值
     */
    @SuppressWarnings("unchecked")
    private Object sanitizeValue(Object value) {
        if (value == null) {
            return null;
        }
        
        if (value instanceof String) {
            return sanitizeString((String) value);
        }
        
        if (value instanceof Map) {
            return sanitizeAttributes((Map<String, Object>) value);
        }
        
        if (value instanceof List) {
            return sanitizeList((List<?>) value);
        }
        
        return value;
    }

    /**
     * 脱敏字符串
     * 
     * @param value 原始字符串
     * @return 脱敏后的字符串
     */
    private String sanitizeString(String value) {
        if (value == null || value.isEmpty()) {
            return value;
        }
        
        String sanitized = value;
        
        // 应用所有敏感模式
        for (Pattern pattern : SENSITIVE_PATTERNS) {
            sanitized = pattern.matcher(sanitized).replaceAll(MASK);
        }
        
        return sanitized;
    }

    /**
     * 脱敏列表
     * 
     * @param list 原始列表
     * @return 脱敏后的列表
     */
    private List<?> sanitizeList(List<?> list) {
        if (list == null) {
            return null;
        }
        
        List<Object> sanitized = new ArrayList<>();
        for (Object item : list) {
            sanitized.add(sanitizeValue(item));
        }
        
        return sanitized;
    }

    /**
     * 判断键名是否敏感
     * 
     * @param key 键名
     * @return 是否敏感
     */
    private boolean isSensitiveKey(String key) {
        if (key == null || key.isEmpty()) {
            return false;
        }
        
        String lowerKey = key.toLowerCase();
        
        for (String pattern : SENSITIVE_KEY_PATTERNS) {
            if (lowerKey.contains(pattern.toLowerCase())) {
                return true;
            }
        }
        
        return false;
    }

    /**
     * 脱敏日志内容
     * 
     * @param content 日志内容
     * @return 脱敏后的内容
     */
    public String sanitizeLogContent(String content) {
        if (content == null || content.isEmpty()) {
            return content;
        }
        
        String sanitized = content;
        
        // 应用所有敏感模式
        for (Pattern pattern : SENSITIVE_PATTERNS) {
            sanitized = pattern.matcher(sanitized).replaceAll(MASK);
        }
        
        return sanitized;
    }
}
