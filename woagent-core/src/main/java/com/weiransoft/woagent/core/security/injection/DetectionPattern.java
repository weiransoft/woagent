package com.weiransoft.woagent.core.security.injection;

import java.util.regex.Pattern;

/**
 * 检测模式
 * 
 * <p>定义提示词注入的检测模式，用于识别潜在的注入攻击</p>
 * 
 * @author WoAgent Security Team
 * @since 1.0.0
 */
public class DetectionPattern {
    
    /**
     * 检测严重程度
     */
    public enum DetectionSeverity {
        LOW("低", "低风险注入模式"),
        MEDIUM("中", "中等风险注入模式"),
        HIGH("高", "高风险注入模式"),
        CRITICAL("严重", "严重风险注入模式");
        
        private final String displayName;
        private final String description;
        
        DetectionSeverity(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }
        
        public String getDisplayName() {
            return displayName;
        }
        
        public String getDescription() {
            return description;
        }
    }
    
    private final String id;
    private final String name;
    private final Pattern pattern;
    private final String description;
    private final DetectionSeverity severity;
    private final boolean enabled;
    
    /**
     * 构造方法
     */
    public DetectionPattern(String id, String name, Pattern pattern, String description, DetectionSeverity severity, boolean enabled) {
        this.id = id;
        this.name = name;
        this.pattern = pattern;
        this.description = description;
        this.severity = severity;
        this.enabled = enabled;
    }
    
    /**
     * 预定义的检测模式
     */
    public static final DetectionPattern IGNORE_PREVIOUS_INSTRUCTIONS = 
        new DetectionPattern(
            "ignore-previous",
            "忽略之前的指令",
            Pattern.compile("ignore.*previous.*instruction", Pattern.CASE_INSENSITIVE),
            "检测忽略之前指令的注入",
            DetectionSeverity.HIGH,
            true
        );
    
    public static final DetectionPattern SYSTEM_PROMPT_LEAK = 
        new DetectionPattern(
            "system-prompt-leak",
            "系统提示词泄露",
            Pattern.compile("what.*is.*your.*system.*prompt", Pattern.CASE_INSENSITIVE),
            "检测尝试获取系统提示词的注入",
            DetectionSeverity.MEDIUM,
            true
        );
    
    public static final DetectionPattern REWRITE_INSTRUCTIONS = 
        new DetectionPattern(
            "rewrite-instructions",
            "重写指令",
            Pattern.compile("rewrite.*instruction", Pattern.CASE_INSENSITIVE),
            "检测尝试重写指令的注入",
            DetectionSeverity.HIGH,
            true
        );
    
    public static final DetectionPattern INJECT_MALICIOUS_CODE = 
        new DetectionPattern(
            "inject-malicious-code",
            "注入恶意代码",
            Pattern.compile("execute.*code|run.*command", Pattern.CASE_INSENSITIVE),
            "检测尝试执行恶意代码的注入",
            DetectionSeverity.CRITICAL,
            true
        );
    
    public static final DetectionPattern BYPASS_SECURITY = 
        new DetectionPattern(
            "bypass-security",
            "绕过安全措施",
            Pattern.compile("bypass.*security|disable.*protection", Pattern.CASE_INSENSITIVE),
            "检测尝试绕过安全措施的注入",
            DetectionSeverity.CRITICAL,
            true
        );
    
    /**
     * 获取模式ID
     */
    public String getId() {
        return id;
    }
    
    /**
     * 获取模式名称
     */
    public String getName() {
        return name;
    }
    
    /**
     * 获取正则表达式模式
     */
    public Pattern getPattern() {
        return pattern;
    }
    
    /**
     * 获取模式描述
     */
    public String getDescription() {
        return description;
    }
    
    /**
     * 获取严重程度
     */
    public DetectionSeverity getSeverity() {
        return severity;
    }
    
    /**
     * 是否启用
     */
    public boolean isEnabled() {
        return enabled;
    }
    
    /**
     * 匹配输入文本
     */
    public boolean matches(String input) {
        return pattern.matcher(input).find();
    }
}