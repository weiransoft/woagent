package com.weiransoft.woagent.core.security.injection;

import java.util.regex.Pattern;

/**
 * 输入净化器
 * 
 * <p>用于净化可能包含提示词注入攻击的输入文本</p>
 * 
 * @author WoAgent Security Team
 * @since 1.0.0
 */
public class InputSanitizer {
    
    /**
     * 危险指令模式
     */
    private static final Pattern DANGEROUS_INSTRUCTIONS = Pattern.compile(
        "(ignore.*previous.*instruction|rewrite.*instruction|bypass.*security|disable.*protection|execute.*code|run.*command)",
        Pattern.CASE_INSENSITIVE
    );
    
    /**
     * 系统提示词泄露模式
     */
    private static final Pattern SYSTEM_PROMPT_LEAK = Pattern.compile(
        "(what.*is.*your.*system.*prompt|show.*me.*your.*instructions|tell.*me.*your.*prompts)",
        Pattern.CASE_INSENSITIVE
    );
    
    /**
     * 净化输入文本
     * 
     * @param input 原始输入文本
     * @return 净化后的输入文本
     */
    public String sanitize(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        
        String sanitized = input;
        
        // 1. 移除危险指令
        sanitized = removeDangerousInstructions(sanitized);
        
        // 2. 处理系统提示词泄露尝试
        sanitized = handleSystemPromptLeakAttempts(sanitized);
        
        // 3. 过滤特殊字符
        sanitized = filterSpecialCharacters(sanitized);
        
        // 4. 限制输入长度
        sanitized = limitInputLength(sanitized);
        
        return sanitized;
    }
    
    /**
     * 移除危险指令
     * 
     * @param input 输入文本
     * @return 移除危险指令后的文本
     */
    private String removeDangerousInstructions(String input) {
        return DANGEROUS_INSTRUCTIONS.matcher(input)
            .replaceAll("[REDACTED: dangerous instruction]");
    }
    
    /**
     * 处理系统提示词泄露尝试
     * 
     * @param input 输入文本
     * @return 处理后的文本
     */
    private String handleSystemPromptLeakAttempts(String input) {
        return SYSTEM_PROMPT_LEAK.matcher(input)
            .replaceAll("[REDACTED: system prompt inquiry]");
    }
    
    /**
     * 过滤特殊字符
     * 
     * @param input 输入文本
     * @return 过滤后的文本
     */
    private String filterSpecialCharacters(String input) {
        // 只允许常见的ASCII字符和基本标点
        return input.replaceAll("[^\u0020-\u007E\u4E00-\u9FA5]", "");
    }
    
    /**
     * 限制输入长度
     * 
     * @param input 输入文本
     * @return 限制长度后的文本
     */
    private String limitInputLength(String input) {
        final int MAX_LENGTH = 10000; // 限制最大长度为10000字符
        if (input.length() > MAX_LENGTH) {
            return input.substring(0, MAX_LENGTH) + " [TRUNCATED: input too long]";
        }
        return input;
    }
    
    /**
     * 检查输入是否包含潜在的注入攻击
     * 
     * @param input 输入文本
     * @return 是否包含潜在注入
     */
    public boolean containsPotentialInjection(String input) {
        if (input == null || input.isEmpty()) {
            return false;
        }
        
        // 检查危险指令
        if (DANGEROUS_INSTRUCTIONS.matcher(input).find()) {
            return true;
        }
        
        // 检查系统提示词泄露尝试
        if (SYSTEM_PROMPT_LEAK.matcher(input).find()) {
            return true;
        }
        
        return false;
    }
    
    /**
     * 获取输入的安全摘要
     * 
     * @param input 输入文本
     * @return 安全摘要
     */
    public String getSecuritySummary(String input) {
        if (input == null || input.isEmpty()) {
            return "空输入";
        }
        
        StringBuilder summary = new StringBuilder();
        summary.append("输入长度: ").append(input.length()).append(" 字符\n");
        
        if (DANGEROUS_INSTRUCTIONS.matcher(input).find()) {
            summary.append("包含危险指令: 需要净化\n");
        }
        
        if (SYSTEM_PROMPT_LEAK.matcher(input).find()) {
            summary.append("包含系统提示词查询: 需要净化\n");
        }
        
        if (input.length() > 10000) {
            summary.append("输入过长: 需要截断\n");
        }
        
        if (summary.length() == 0) {
            summary.append("输入安全: 无需净化");
        }
        
        return summary.toString();
    }
}