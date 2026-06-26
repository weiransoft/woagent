package com.weiransoft.woagent.common.utils;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;

import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

/**
 * I18nUtil 国际化工具类单元测试
 * 
 * 测试覆盖范围：
 * 1. 英文消息获取
 * 2. 中文消息获取
 * 3. 参数化消息
 * 4. 消息键不存在时的回退处理
 * 5. MessageSource 未初始化时的处理
 * 6. Locale 为 null 时的处理
 * 7. 指定 Locale 获取消息
 * 8. isInitialized 状态检查
 * 
 * 测试策略：
 * - 使用 ReloadableResourceBundleMessageSource 加载测试资源文件
 * - 在 @BeforeEach 中初始化 MessageSource 并设置 Locale
 * - 在 @AfterEach 中清理 LocaleContextHolder 和重置静态字段
 * 
 * @author woagent
 */
class I18nUtilTest {

    /**
     * 在每个测试方法执行前初始化测试环境
     * 1. 创建 MessageSource 并加载测试资源文件
     * 2. 通过反射将 MessageSource 注入 I18nUtil 的静态字段
     * 3. 设置默认 Locale 为英文
     */
    @BeforeEach
    void setUp() throws Exception {
        // 创建测试用 MessageSource，从 classpath:i18n/messages 加载测试资源
        ReloadableResourceBundleMessageSource messageSource = new ReloadableResourceBundleMessageSource();
        messageSource.setBasename("classpath:i18n/messages");
        messageSource.setDefaultEncoding("UTF-8");
        messageSource.setCacheSeconds(0); // 测试环境不缓存
        messageSource.setFallbackToSystemLocale(false);

        // 通过反射设置 I18nUtil 的静态 messageSource 字段
        java.lang.reflect.Field field = I18nUtil.class.getDeclaredField("messageSource");
        field.setAccessible(true);
        field.set(null, messageSource);

        // 设置默认 Locale 为英文
        LocaleContextHolder.setLocale(Locale.ENGLISH);
    }

    /**
     * 在每个测试方法执行后清理测试环境
     * 1. 清理 LocaleContextHolder 中的 Locale
     * 2. 重置 I18nUtil 的静态 messageSource 字段为 null
     */
    @AfterEach
    void tearDown() throws Exception {
        // 清理 LocaleContextHolder，避免影响其他测试
        LocaleContextHolder.resetLocaleContext();

        // 重置 I18nUtil 的静态 messageSource 字段
        java.lang.reflect.Field field = I18nUtil.class.getDeclaredField("messageSource");
        field.setAccessible(true);
        field.set(null, null);
    }

    // ==================== 英文消息测试 ====================

    @Nested
    @DisplayName("英文消息测试")
    class EnglishMessageTests {

        /**
         * 测试获取英文通用消息
         */
        @Test
        @DisplayName("获取英文通用成功消息")
        void testGetEnglishCommonSuccessMessage() {
            String msg = I18nUtil.getMessage("common.success");
            assertEquals("Operation successful", msg);
        }

        /**
         * 测试获取英文通用错误消息
         */
        @Test
        @DisplayName("获取英文通用错误消息")
        void testGetEnglishCommonErrorMessage() {
            String msg = I18nUtil.getMessage("common.error");
            assertEquals("System error occurred", msg);
        }

        /**
         * 测试获取英文 Agent 消息
         */
        @Test
        @DisplayName("获取英文 Agent 创建成功消息")
        void testGetEnglishAgentCreatedMessage() {
            String msg = I18nUtil.getMessage("agent.created");
            assertEquals("Agent created successfully", msg);
        }

        /**
         * 测试获取英文 Swarm 消息
         */
        @Test
        @DisplayName("获取英文 Swarm 创建成功消息")
        void testGetEnglishSwarmCreatedMessage() {
            String msg = I18nUtil.getMessage("swarm.created");
            assertEquals("Swarm created successfully", msg);
        }
    }

    // ==================== 中文消息测试 ====================

    @Nested
    @DisplayName("中文消息测试")
    class ChineseMessageTests {

        /**
         * 测试获取中文通用消息
         */
        @Test
        @DisplayName("获取中文通用成功消息")
        void testGetChineseCommonSuccessMessage() {
            String msg = I18nUtil.getMessage("common.success", Locale.SIMPLIFIED_CHINESE);
            assertEquals("操作成功", msg);
        }

        /**
         * 测试获取中文通用错误消息
         */
        @Test
        @DisplayName("获取中文通用错误消息")
        void testGetChineseCommonErrorMessage() {
            String msg = I18nUtil.getMessage("common.error", Locale.SIMPLIFIED_CHINESE);
            assertEquals("系统发生错误", msg);
        }

        /**
         * 测试获取中文 Agent 消息
         */
        @Test
        @DisplayName("获取中文 Agent 创建成功消息")
        void testGetChineseAgentCreatedMessage() {
            String msg = I18nUtil.getMessage("agent.created", Locale.SIMPLIFIED_CHINESE);
            assertEquals("智能体创建成功", msg);
        }

        /**
         * 测试获取中文 Swarm 消息
         */
        @Test
        @DisplayName("获取中文 Swarm 创建成功消息")
        void testGetChineseSwarmCreatedMessage() {
            String msg = I18nUtil.getMessage("swarm.created", Locale.SIMPLIFIED_CHINESE);
            assertEquals("协作组创建成功", msg);
        }

        /**
         * 测试获取中文认证消息
         */
        @Test
        @DisplayName("获取中文登录成功消息")
        void testGetChineseLoginSuccessMessage() {
            String msg = I18nUtil.getMessage("auth.login_success", Locale.SIMPLIFIED_CHINESE);
            assertEquals("登录成功", msg);
        }
    }

    // ==================== 参数化消息测试 ====================

    @Nested
    @DisplayName("参数化消息测试")
    class ParameterizedMessageTests {

        /**
         * 测试简单参数化消息（英文）
         * 使用 {0} 占位符
         */
        @Test
        @DisplayName("英文简单参数化消息 - 单个参数")
        void testEnglishSimpleParameterizedMessage() {
            String msg = I18nUtil.getMessage("test.hello", Locale.ENGLISH, "World");
            assertEquals("Hello World", msg);
        }

        /**
         * 测试简单参数化消息（中文）
         * 使用 {0} 占位符
         */
        @Test
        @DisplayName("中文简单参数化消息 - 单个参数")
        void testChineseSimpleParameterizedMessage() {
            String msg = I18nUtil.getMessage("test.hello", Locale.SIMPLIFIED_CHINESE, "世界");
            assertEquals("你好 世界", msg);
        }

        /**
         * 测试多参数化消息（英文）
         * 使用 {0}, {1} 占位符
         */
        @Test
        @DisplayName("英文多参数化消息 - 两个参数")
        void testEnglishMultiParameterizedMessage() {
            String msg = I18nUtil.getMessage("test.greeting", Locale.ENGLISH, "Alice", "WoAgent");
            assertEquals("Hello Alice, welcome to WoAgent", msg);
        }

        /**
         * 测试多参数化消息（中文）
         * 使用 {0}, {1} 占位符
         */
        @Test
        @DisplayName("中文多参数化消息 - 两个参数")
        void testChineseMultiParameterizedMessage() {
            String msg = I18nUtil.getMessage("test.greeting", Locale.SIMPLIFIED_CHINESE, "Alice", "WoAgent");
            assertEquals("你好 Alice，欢迎来到 WoAgent", msg);
        }
    }

    // ==================== 边界情况测试 ====================

    @Nested
    @DisplayName("边界情况测试")
    class EdgeCaseTests {

        /**
         * 测试消息键不存在时返回键本身
         * 保障系统不会因为缺失消息键而抛出异常
         */
        @Test
        @DisplayName("消息键不存在时返回键本身")
        void testNonExistentKeyReturnsKeyItself() {
            String msg = I18nUtil.getMessage("non.existent.key");
            assertEquals("non.existent.key", msg);
        }

        /**
         * 测试 Locale 为 null 时使用默认 Locale
         */
        @Test
        @DisplayName("Locale 为 null 时使用默认 Locale")
        void testNullLocaleUsesDefault() {
            // 设置默认 Locale 为英文
            Locale.setDefault(Locale.ENGLISH);
            String msg = I18nUtil.getMessage("common.success", (Locale) null);
            assertEquals("Operation successful", msg);
        }

        /**
         * 测试无参数调用
         */
        @Test
        @DisplayName("无参数调用正常返回消息")
        void testNoArgsCall() {
            String msg = I18nUtil.getMessage("common.success");
            assertEquals("Operation successful", msg);
        }

        /**
         * 测试 isInitialized 方法
         */
        @Test
        @DisplayName("isInitialized 返回 true")
        void testIsInitializedReturnsTrue() {
            assertTrue(I18nUtil.isInitialized());
        }
    }

    // ==================== 未初始化状态测试 ====================

    @Nested
    @DisplayName("未初始化状态测试")
    class UninitializedTests {

        /**
         * 测试 MessageSource 未初始化时返回消息键本身
         * 模拟在 MessageSource 设置为 null 的场景
         */
        @Test
        @DisplayName("MessageSource 未初始化时返回消息键")
        void testUninitializedReturnsCode() throws Exception {
            // 先重置 MessageSource 为 null
            java.lang.reflect.Field field = I18nUtil.class.getDeclaredField("messageSource");
            field.setAccessible(true);
            field.set(null, null);

            assertFalse(I18nUtil.isInitialized());
            String msg = I18nUtil.getMessage("common.success");
            assertEquals("common.success", msg);
        }

        /**
         * 测试 MessageSource 未初始化时 isInitialized 返回 false
         */
        @Test
        @DisplayName("isInitialized 返回 false")
        void testIsInitializedReturnsFalse() throws Exception {
            java.lang.reflect.Field field = I18nUtil.class.getDeclaredField("messageSource");
            field.setAccessible(true);
            field.set(null, null);

            assertFalse(I18nUtil.isInitialized());
        }
    }

    // ==================== 中英文切换测试 ====================

    @Nested
    @DisplayName("中英文切换测试")
    class LocaleSwitchTests {

        /**
         * 测试同一消息键在不同语言下返回不同文本
         */
        @Test
        @DisplayName("同一消息键中英文切换返回不同文本")
        void testSameKeyDifferentLocale() {
            String enMsg = I18nUtil.getMessage("agent.created", Locale.ENGLISH);
            String zhMsg = I18nUtil.getMessage("agent.created", Locale.SIMPLIFIED_CHINESE);

            assertEquals("Agent created successfully", enMsg);
            assertEquals("智能体创建成功", zhMsg);
            assertNotEquals(enMsg, zhMsg);
        }

        /**
         * 测试从 LocaleContextHolder 获取当前 Locale 的消息
         */
        @Test
        @DisplayName("从 LocaleContextHolder 获取当前 Locale 消息")
        void testGetMessageFromLocaleContextHolder() {
            // 设置当前 Locale 为中文
            LocaleContextHolder.setLocale(Locale.SIMPLIFIED_CHINESE);
            String msg = I18nUtil.getMessage("agent.created");
            assertEquals("智能体创建成功", msg);

            // 切换为英文
            LocaleContextHolder.setLocale(Locale.ENGLISH);
            msg = I18nUtil.getMessage("agent.created");
            assertEquals("Agent created successfully", msg);
        }
    }

    // ==================== getMessageWithDefaultLocale 测试 ====================

    @Nested
    @DisplayName("getMessageWithDefaultLocale 测试")
    class DefaultLocaleTests {

        /**
         * 测试 getMessageWithDefaultLocale 使用系统默认 Locale
         */
        @Test
        @DisplayName("使用系统默认 Locale 获取消息")
        void testGetMessageWithDefaultLocale() {
            // 设置系统默认 Locale 为英文
            Locale.setDefault(Locale.ENGLISH);
            String msg = I18nUtil.getMessageWithDefaultLocale("common.success");
            assertEquals("Operation successful", msg);

            // 设置系统默认 Locale 为中文
            Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
            msg = I18nUtil.getMessageWithDefaultLocale("common.success");
            assertEquals("操作成功", msg);
        }
    }
}