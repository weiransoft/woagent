package com.weiransoft.woagent.api.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.MessageSource;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.web.server.i18n.AcceptHeaderLocaleContextResolver;
import org.springframework.web.server.i18n.LocaleContextResolver;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * I18nConfig 国际化配置类单元测试
 * 
 * 直接实例化 I18nConfig 并调用其 @Bean 方法进行验证，
 * 避免加载完整的 Spring 上下文，提高测试速度和稳定性。
 * 
 * 验证内容：
 * 1. MessageSource Bean 创建和类型正确性
 * 2. LocaleContextResolver Bean 创建和类型正确性
 * 3. LocaleContextResolver 配置属性（默认语言、支持语言列表）
 * 4. 消息资源文件加载正确性（中英文消息）
 * 5. 消息键不存在时的回退处理
 * 6. 所有关键消息键在中英文资源中都有定义
 * 7. 所有消息模块的覆盖率
 * 
 * @author woagent
 */
class I18nConfigTest {

    /**
     * 创建 I18nConfig 实例
     */
    private final I18nConfig i18nConfig = new I18nConfig();

    // ==================== Bean 创建验证 ====================

    /**
     * 测试 MessageSource Bean 创建
     * 验证返回类型为 ReloadableResourceBundleMessageSource
     */
    @Test
    @DisplayName("MessageSource Bean 正确创建")
    void testMessageSourceBeanCreated() {
        MessageSource messageSource = i18nConfig.messageSource();
        assertNotNull(messageSource, "MessageSource Bean 不应为 null");
        assertTrue(messageSource instanceof ReloadableResourceBundleMessageSource,
            "MessageSource 应为 ReloadableResourceBundleMessageSource 类型");
    }

    /**
     * 测试 LocaleContextResolver Bean 创建
     * 验证返回类型为 AcceptHeaderLocaleContextResolver
     */
    @Test
    @DisplayName("LocaleContextResolver Bean 正确创建")
    void testLocaleContextResolverBeanCreated() {
        LocaleContextResolver localeContextResolver = i18nConfig.localeContextResolver();
        assertNotNull(localeContextResolver, "LocaleContextResolver Bean 不应为 null");
        assertTrue(localeContextResolver instanceof AcceptHeaderLocaleContextResolver,
            "LocaleContextResolver 应为 AcceptHeaderLocaleContextResolver 类型");
    }

    // ==================== LocaleContextResolver 配置验证 ====================

    /**
     * 测试 LocaleContextResolver 默认语言配置
     * 验证默认语言为英文
     */
    @Test
    @DisplayName("LocaleContextResolver 默认语言为英文")
    void testLocaleContextResolverDefaultLocale() {
        LocaleContextResolver localeContextResolver = i18nConfig.localeContextResolver();
        AcceptHeaderLocaleContextResolver resolver = 
            (AcceptHeaderLocaleContextResolver) localeContextResolver;
        assertEquals(Locale.ENGLISH, resolver.getDefaultLocale(),
            "默认语言应设置为英文");
    }

    /**
     * 测试 LocaleContextResolver 支持的语言列表
     * 验证支持英文和简体中文
     */
    @Test
    @DisplayName("LocaleContextResolver 支持语言列表包含英文和中文")
    void testLocaleContextResolverSupportedLocales() {
        LocaleContextResolver localeContextResolver = i18nConfig.localeContextResolver();
        AcceptHeaderLocaleContextResolver resolver = 
            (AcceptHeaderLocaleContextResolver) localeContextResolver;
        assertNotNull(resolver.getSupportedLocales(), "支持的语言列表不应为 null");
        assertTrue(resolver.getSupportedLocales().contains(Locale.ENGLISH),
            "支持的语言列表应包含英文");
        assertTrue(resolver.getSupportedLocales().contains(Locale.SIMPLIFIED_CHINESE),
            "支持的语言列表应包含简体中文");
    }

    // ==================== 消息加载验证 ====================

    /**
     * 测试英文消息加载
     * 验证 MessageSource 能正确加载英文消息资源
     */
    @Test
    @DisplayName("英文消息正确加载")
    void testEnglishMessageLoading() {
        MessageSource messageSource = i18nConfig.messageSource();
        String msg = messageSource.getMessage("common.success", null, Locale.ENGLISH);
        assertEquals("Operation successful", msg);
    }

    /**
     * 测试中文消息加载
     * 验证 MessageSource 能正确加载中文消息资源
     */
    @Test
    @DisplayName("中文消息正确加载")
    void testChineseMessageLoading() {
        MessageSource messageSource = i18nConfig.messageSource();
        String msg = messageSource.getMessage("common.success", null, Locale.SIMPLIFIED_CHINESE);
        assertEquals("操作成功", msg);
    }

    /**
     * 测试中文 UTF-8 编码正确性
     * 验证中文特殊字符能正确显示
     */
    @Test
    @DisplayName("UTF-8 编码正确 - 中文消息正确显示")
    void testUtf8EncodingForChinese() {
        MessageSource messageSource = i18nConfig.messageSource();
        // 验证包含复杂中文的消息
        String msg = messageSource.getMessage("auth.login_failed", null, Locale.SIMPLIFIED_CHINESE);
        assertEquals("登录失败，请检查您的凭据", msg);
    }

    /**
     * 测试消息键不存在时的回退
     * 验证当消息键不存在时，返回默认值
     */
    @Test
    @DisplayName("不存在的消息键返回默认值")
    void testNonExistentKeyFallback() {
        MessageSource messageSource = i18nConfig.messageSource();
        String msg = messageSource.getMessage("non.existent.key", null, 
            "non.existent.key", Locale.ENGLISH);
        assertEquals("non.existent.key", msg);
    }

    // ==================== 中英文切换验证 ====================

    /**
     * 测试同一消息键在中英文下返回不同文本
     */
    @Test
    @DisplayName("同一消息键中英文切换返回不同文本")
    void testSameKeyDifferentLocale() {
        MessageSource messageSource = i18nConfig.messageSource();
        String enMsg = messageSource.getMessage("agent.created", null, Locale.ENGLISH);
        String zhMsg = messageSource.getMessage("agent.created", null, Locale.SIMPLIFIED_CHINESE);

        assertEquals("Agent created successfully", enMsg);
        assertEquals("智能体创建成功", zhMsg);
        assertNotEquals(enMsg, zhMsg, "中英文消息应不同");
    }

    /**
     * 测试 fallbackToSystemLocale 配置
     * 验证在中文系统环境下请求英文消息时不会回退到中文
     * 通过保存和恢复系统默认 Locale 来测试
     */
    @Test
    @DisplayName("fallbackToSystemLocale 为 false - 英文请求不会回退到中文")
    void testFallbackToSystemLocaleDisabled() {
        // 保存当前系统默认 Locale
        Locale originalDefault = Locale.getDefault();
        try {
            // 设置系统默认 Locale 为中文
            Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
            
            MessageSource messageSource = i18nConfig.messageSource();
            // 请求英文消息，不应该回退到中文
            String msg = messageSource.getMessage("common.success", null, Locale.ENGLISH);
            assertEquals("Operation successful", msg,
                "在中文系统环境下请求英文消息，应返回英文而非中文");
        } finally {
            // 恢复原始系统默认 Locale
            Locale.setDefault(originalDefault);
        }
    }

    // ==================== 配置完整性验证 ====================

    /**
     * 测试所有关键消息键在英文资源中都有定义
     */
    @Test
    @DisplayName("关键消息键在英文资源中都有定义")
    void testKeyMessagesExistInEnglish() {
        MessageSource messageSource = i18nConfig.messageSource();

        // 通用消息
        assertNotNull(messageSource.getMessage("common.success", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("common.error", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("common.not_found", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("common.unauthorized", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("common.internal_error", null, Locale.ENGLISH));

        // 认证消息
        assertNotNull(messageSource.getMessage("auth.login_success", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("auth.login_failed", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("auth.token_invalid", null, Locale.ENGLISH));

        // Agent 消息
        assertNotNull(messageSource.getMessage("agent.created", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("agent.not_found", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("agent.deleted", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("agent.execution_failed", null, Locale.ENGLISH));

        // Swarm 消息
        assertNotNull(messageSource.getMessage("swarm.created", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("swarm.not_found", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("swarm.member_added", null, Locale.ENGLISH));
    }

    /**
     * 测试所有关键消息键在中文资源中都有定义
     */
    @Test
    @DisplayName("关键消息键在中文资源中都有定义")
    void testKeyMessagesExistInChinese() {
        MessageSource messageSource = i18nConfig.messageSource();

        // 通用消息
        assertNotNull(messageSource.getMessage("common.success", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("common.error", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("common.not_found", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("common.unauthorized", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("common.internal_error", null, Locale.SIMPLIFIED_CHINESE));

        // 认证消息
        assertNotNull(messageSource.getMessage("auth.login_success", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("auth.login_failed", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("auth.token_invalid", null, Locale.SIMPLIFIED_CHINESE));

        // Agent 消息
        assertNotNull(messageSource.getMessage("agent.created", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("agent.not_found", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("agent.deleted", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("agent.execution_failed", null, Locale.SIMPLIFIED_CHINESE));

        // Swarm 消息
        assertNotNull(messageSource.getMessage("swarm.created", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("swarm.not_found", null, Locale.SIMPLIFIED_CHINESE));
        assertNotNull(messageSource.getMessage("swarm.member_added", null, Locale.SIMPLIFIED_CHINESE));
    }

    /**
     * 测试所有消息模块的覆盖率
     * 验证 task、workflow、approval、tool、memory、database、llm、system、validation、config 模块的消息都已定义
     */
    @Test
    @DisplayName("所有消息模块都有定义")
    void testAllMessageModulesExist() {
        MessageSource messageSource = i18nConfig.messageSource();

        // 任务消息
        assertNotNull(messageSource.getMessage("task.created", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("task.not_found", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("task.execution_failed", null, Locale.ENGLISH));

        // 工作流消息
        assertNotNull(messageSource.getMessage("workflow.created", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("workflow.not_found", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("workflow.execution_failed", null, Locale.ENGLISH));

        // 审批消息
        assertNotNull(messageSource.getMessage("approval.created", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("approval.not_found", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("approval.approved", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("approval.rejected", null, Locale.ENGLISH));

        // 工具消息
        assertNotNull(messageSource.getMessage("tool.execution_success", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("tool.execution_failed", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("tool.not_found", null, Locale.ENGLISH));

        // 记忆消息
        assertNotNull(messageSource.getMessage("memory.saved", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("memory.not_found", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("memory.storage_failed", null, Locale.ENGLISH));

        // 数据库消息
        assertNotNull(messageSource.getMessage("database.error", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("database.connection_error", null, Locale.ENGLISH));

        // LLM 消息
        assertNotNull(messageSource.getMessage("llm.service_error", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("llm.service_unavailable", null, Locale.ENGLISH));

        // 系统消息
        assertNotNull(messageSource.getMessage("system.health_ok", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("system.maintenance", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("system.busy", null, Locale.ENGLISH));

        // 验证消息
        assertNotNull(messageSource.getMessage("validation.not_null", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("validation.email", null, Locale.ENGLISH));

        // 配置消息
        assertNotNull(messageSource.getMessage("config.saved", null, Locale.ENGLISH));
        assertNotNull(messageSource.getMessage("config.not_found", null, Locale.ENGLISH));
    }
}