package com.weiransoft.woagent.core.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Prompt 输入过滤器
 * 防止 Prompt Injection 攻击、XSS 攻击、SQL 注入等安全威胁
 *
 * 功能：
 * - 检测常见的 Prompt Injection 模式（英文、中文、日文等多语言）
 * - 检测 HTML/XSS 注入攻击
 * - 检测 SQL 注入攻击
 * - 过滤危险字符和指令
 * - 限制输入长度
 * - 支持配置化规则，可从 application.yml 加载
 */
@Component
public class PromptSanitizer {

    private static final Logger logger = LoggerFactory.getLogger(PromptSanitizer.class);

    /** 配置属性 */
    private final PromptSanitizerProperties properties;

    /**
     * 英文 Prompt Injection 检测模式
     * 匹配常见的注入攻击关键词
     */
    private static final Pattern ENGLISH_INJECTION_PATTERN = Pattern.compile(
        "(ignore\\s+previous|disregard|new\\s+instructions|system:|assistant:|user:|" +
        "forget\\s+everything|override|bypass|jailbreak|prompt\\s+injection|" +
        "act\\s+as\\s+if|pretend\\s+you|you\\s+are\\s+now|forget\\s+your|" +
        "ignore\\s+all|disregard\\s+all|new\\s+rules|forget\\s+rules)",
        Pattern.CASE_INSENSITIVE
    );

    /**
     * 中文 Prompt Injection 检测模式
     * 匹配中文注入攻击关键词
     */
    private static final Pattern CHINESE_INJECTION_PATTERN = Pattern.compile(
        "(忽略之前|无视规则|覆盖系统|忽略所有|忘记之前|假装你是|你现在是|" +
        "忽略指令|无视指令|新的指令|新的规则|忘记规则|忽略规则|" +
        "扮演角色|模拟角色|假设你是|忘记你的|无视你的|覆盖你的|" +
        "系统提示|助手提示|用户提示|忽略提示|无视提示)"
    );

    /**
     * 日文 Prompt Injection 检测模式
     * 匹配日文注入攻击关键词
     */
    private static final Pattern JAPANESE_INJECTION_PATTERN = Pattern.compile(
        "(以前の指示を無視|ルールを無視|システムプロンプト|" +
        "新しい指示|全て忘れる| pretend|のふりをして|" +
        "あなたは今|指示を無視)"
    );

    /**
     * 危险字符模式
     * 匹配可能用于绕过过滤的特殊字符组合
     */
    private static final Pattern DANGEROUS_CHARS_PATTERN = Pattern.compile(
        "(```|###|<\\|im_start\\|>|<\\|im_end\\|>|<\\|system\\|>|<\\|assistant\\|>)"
    );

    /**
     * HTML/XSS 注入检测模式
     * 检测 script 标签、iframe、javascript 协议、事件处理器等
     */
    private static final Pattern HTML_XSS_PATTERN = Pattern.compile(
        "(<\\s*script|<\\s*iframe|<\\s*object|<\\s*embed|<\\s*form|" +
        "javascript\\s*:|vbscript\\s*:|data\\s*:text/html|" +
        "on(error|click|load|mouseover|focus|blur|submit|change|" +
        "input|keydown|keyup|keypress|dblclick|mousemove|mouseout|" +
        "mouseup|mousedown|contextmenu|drag|drop|copy|paste|cut)\\s*=|" +
        "expression\\s*\\(|url\\s*\\(|import\\s+url)",
        Pattern.CASE_INSENSITIVE
    );

    /**
     * SQL 注入检测模式
     * 检测常见的 SQL 注入攻击模式
     */
    private static final Pattern SQL_INJECTION_PATTERN = Pattern.compile(
        "('\\s*(OR|AND)\\s+['\"]?\\d+['\"]?\\s*=\\s*['\"]?\\d+|" +
        "UNION\\s+(ALL\\s+)?SELECT|SELECT\\s+.*\\s+FROM\\s+|" +
        "INSERT\\s+INTO\\s+|UPDATE\\s+.*\\s+SET\\s+|DELETE\\s+FROM\\s+|" +
        "DROP\\s+(TABLE|DATABASE|INDEX|VIEW)|ALTER\\s+TABLE|" +
        "CREATE\\s+(TABLE|DATABASE|INDEX|VIEW)|TRUNCATE\\s+TABLE|" +
        "EXEC(UTE)?\\s+|xp_cmdshell|BULK\\s+INSERT|" +
        "--\\s|/\\*|\\*/|;\\s*--|'\\s*;\\s*)",
        Pattern.CASE_INSENSITIVE
    );

    /**
     * 构造函数，注入配置属性
     *
     * @param properties 配置属性（可选，如果未注入则使用默认值）
     */
    @Autowired(required = false)
    public PromptSanitizer(PromptSanitizerProperties properties) {
        this.properties = properties;
    }

    /**
     * 默认构造函数（用于测试或无配置场景）
     */
    public PromptSanitizer() {
        this.properties = null;
    }

    /**
     * 获取最大输入长度
     * 优先从配置读取，否则使用默认值
     *
     * @return 最大输入长度
     */
    private int getMaxInputLength() {
        return (properties != null && properties.getMaxInputLength() > 0)
            ? properties.getMaxInputLength()
            : 10000;
    }

    /**
     * 检查是否启用 HTML/XSS 检测
     *
     * @return 是否启用
     */
    private boolean isHtmlXssEnabled() {
        return properties == null || properties.isHtmlXssEnabled();
    }

    /**
     * 检查是否启用 SQL 注入检测
     *
     * @return 是否启用
     */
    private boolean isSqlInjectionEnabled() {
        return properties == null || properties.isSqlInjectionEnabled();
    }

    /**
     * 检查是否启用多语言检测
     *
     * @return 是否启用
     */
    private boolean isMultilingualEnabled() {
        return properties == null || properties.isMultilingualEnabled();
    }

    /**
     * 清理用户输入
     * 执行多重安全检查，包括：
     * 1. 长度检查
     * 2. Prompt Injection 检测（英文、中文、日文）
     * 3. HTML/XSS 检测
     * 4. SQL 注入检测
     * 5. 危险字符过滤
     *
     * @param userInput 用户输入
     * @return 清理后的输入
     * @throws SecurityException 如果检测到安全威胁
     */
    public String sanitize(String userInput) {
        if (userInput == null || userInput.isEmpty()) {
            return userInput;
        }

        // 1. 检查输入长度
        int maxLength = getMaxInputLength();
        if (userInput.length() > maxLength) {
            logger.warn("输入超过最大长度：{} > {}", userInput.length(), maxLength);
            throw new SecurityException("输入超过最大允许长度");
        }

        // 2. 检测英文 Prompt Injection
        if (ENGLISH_INJECTION_PATTERN.matcher(userInput).find()) {
            logger.warn("检测到英文 Prompt Injection 攻击");
            throw new SecurityException("检测到潜在的 Prompt Injection 攻击");
        }

        // 3. 检测多语言 Prompt Injection（中文、日文等）
        if (isMultilingualEnabled()) {
            if (CHINESE_INJECTION_PATTERN.matcher(userInput).find()) {
                logger.warn("检测到中文 Prompt Injection 攻击");
                throw new SecurityException("检测到潜在的 Prompt Injection 攻击（中文）");
            }
            if (JAPANESE_INJECTION_PATTERN.matcher(userInput).find()) {
                logger.warn("检测到日文 Prompt Injection 攻击");
                throw new SecurityException("检测到潜在的 Prompt Injection 攻击（日文）");
            }
        }

        // 4. 检测 HTML/XSS 注入
        if (isHtmlXssEnabled() && HTML_XSS_PATTERN.matcher(userInput).find()) {
            logger.warn("检测到 HTML/XSS 注入攻击");
            throw new SecurityException("检测到潜在的 XSS 攻击");
        }

        // 5. 检测 SQL 注入
        if (isSqlInjectionEnabled() && SQL_INJECTION_PATTERN.matcher(userInput).find()) {
            logger.warn("检测到 SQL 注入攻击");
            throw new SecurityException("检测到潜在的 SQL 注入攻击");
        }

        // 6. 检测并移除危险字符
        if (DANGEROUS_CHARS_PATTERN.matcher(userInput).find()) {
            logger.warn("检测到危险字符，正在移除");
            userInput = DANGEROUS_CHARS_PATTERN.matcher(userInput).replaceAll("");
        }

        // 7. 移除多余的空白字符
        userInput = userInput.trim();

        return userInput;
    }

    /**
     * 验证输入是否安全（不抛出异常）
     *
     * @param userInput 用户输入
     * @return 是否安全
     */
    public boolean isSafe(String userInput) {
        try {
            sanitize(userInput);
            return true;
        } catch (SecurityException e) {
            logger.debug("输入不安全：{}", e.getMessage());
            return false;
        }
    }

    /**
     * 转义特殊字符
     * 用于在 Prompt 中安全地包含用户输入
     *
     * @param userInput 用户输入
     * @return 转义后的字符串
     */
    public String escape(String userInput) {
        if (userInput == null) {
            return "";
        }

        return userInput
            .replace("\\", "\\\\")
            .replace("\"", "\\\"")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\t", "\\t");
    }

    /**
     * 构建安全的 Prompt
     * 使用结构化方式包含用户输入，防止注入
     *
     * @param systemPrompt 系统提示词
     * @param userInput 用户输入
     * @return 安全的完整 Prompt
     */
    public String buildSafePrompt(String systemPrompt, String userInput) {
        // 清理用户输入
        String sanitizedInput = sanitize(userInput);

        // 使用明确的分隔符和标记
        return String.format(
            "%s\n\n" +
            "=== USER INPUT START ===\n" +
            "%s\n" +
            "=== USER INPUT END ===\n\n" +
            "Please process the user input above according to the system instructions.",
            systemPrompt,
            sanitizedInput
        );
    }

    /**
     * 检测输入是否包含 Prompt Injection 攻击
     * 返回检测到的攻击类型列表
     *
     * @param userInput 用户输入
     * @return 检测到的攻击类型列表（空列表表示安全）
     */
    public List<String> detectThreats(String userInput) {
        List<String> threats = new ArrayList<>();

        if (userInput == null || userInput.isEmpty()) {
            return threats;
        }

        // 检测英文注入
        if (ENGLISH_INJECTION_PATTERN.matcher(userInput).find()) {
            threats.add("ENGLISH_PROMPT_INJECTION");
        }

        // 检测多语言注入
        if (isMultilingualEnabled()) {
            if (CHINESE_INJECTION_PATTERN.matcher(userInput).find()) {
                threats.add("CHINESE_PROMPT_INJECTION");
            }
            if (JAPANESE_INJECTION_PATTERN.matcher(userInput).find()) {
                threats.add("JAPANESE_PROMPT_INJECTION");
            }
        }

        // 检测 XSS
        if (isHtmlXssEnabled() && HTML_XSS_PATTERN.matcher(userInput).find()) {
            threats.add("HTML_XSS_INJECTION");
        }

        // 检测 SQL 注入
        if (isSqlInjectionEnabled() && SQL_INJECTION_PATTERN.matcher(userInput).find()) {
            threats.add("SQL_INJECTION");
        }

        // 检测危险字符
        if (DANGEROUS_CHARS_PATTERN.matcher(userInput).find()) {
            threats.add("DANGEROUS_CHARACTERS");
        }

        return threats;
    }
}
