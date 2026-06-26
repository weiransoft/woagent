package com.weiransoft.woagent.core.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Prompt 过滤器配置属性
 * 从 application.yml 加载检测规则配置
 * 
 * 配置示例：
 * woagent.security.prompt-sanitizer:
 *   enabled: true
 *   max-input-length: 10000
 *   injection-patterns:
 *     - "ignore\\s+previous"
 *     - "disregard"
 *   html-xss-enabled: true
 *   sql-injection-enabled: true
 */
@Component
@ConfigurationProperties(prefix = "woagent.security.prompt-sanitizer")
public class PromptSanitizerProperties {

    /** 是否启用 Prompt 过滤 */
    private boolean enabled = true;

    /** 最大输入长度 */
    private int maxInputLength = 10000;

    /** Prompt 注入检测模式列表（正则表达式） */
    private List<String> injectionPatterns = new ArrayList<>();

    /** 是否启用 HTML/XSS 检测 */
    private boolean htmlXssEnabled = true;

    /** 是否启用 SQL 注入检测 */
    private boolean sqlInjectionEnabled = true;

    /** 是否启用多语言检测 */
    private boolean multilingualEnabled = true;

    // Getters and Setters

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public int getMaxInputLength() {
        return maxInputLength;
    }

    public void setMaxInputLength(int maxInputLength) {
        this.maxInputLength = maxInputLength;
    }

    public List<String> getInjectionPatterns() {
        return injectionPatterns;
    }

    public void setInjectionPatterns(List<String> injectionPatterns) {
        this.injectionPatterns = injectionPatterns;
    }

    public boolean isHtmlXssEnabled() {
        return htmlXssEnabled;
    }

    public void setHtmlXssEnabled(boolean htmlXssEnabled) {
        this.htmlXssEnabled = htmlXssEnabled;
    }

    public boolean isSqlInjectionEnabled() {
        return sqlInjectionEnabled;
    }

    public void setSqlInjectionEnabled(boolean sqlInjectionEnabled) {
        this.sqlInjectionEnabled = sqlInjectionEnabled;
    }

    public boolean isMultilingualEnabled() {
        return multilingualEnabled;
    }

    public void setMultilingualEnabled(boolean multilingualEnabled) {
        this.multilingualEnabled = multilingualEnabled;
    }
}
