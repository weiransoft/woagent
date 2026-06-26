package com.weiransoft.woagent.api.config;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.web.server.i18n.AcceptHeaderLocaleContextResolver;
import org.springframework.web.server.i18n.LocaleContextResolver;

import java.util.List;
import java.util.Locale;

/**
 * 国际化 (i18n) 配置类
 * 
 * 配置 Spring 国际化支持，包括：
 * 1. MessageSource - 消息资源加载器，从 i18n 目录加载多语言消息资源文件
 * 2. LocaleContextResolver - 区域解析器，从 HTTP Accept-Language 请求头获取用户语言偏好
 * 
 * 支持的国际化语言：
 * - 英文 (English) - 默认语言
 * - 简体中文 (Chinese Simplified)
 * 
 * 使用方式：
 * - 在 Controller 或 Service 中注入 MessageSource 使用
 * - 通过 I18nUtil 工具类静态方法调用
 * - 消息资源文件位于 classpath:i18n/ 目录下
 * 
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
@Configuration
public class I18nConfig {

    /**
     * 消息资源缓存时间（秒）
     * 设置为 3600 秒（1 小时），减少文件 I/O 开销
     */
    private static final int CACHE_SECONDS = 3600;

    /**
     * 默认编码
     * 使用 UTF-8 确保中文等非 ASCII 字符正确显示
     */
    private static final String DEFAULT_ENCODING = "UTF-8";

    /**
     * 消息资源文件基础路径
     * 相对 classpath 的路径，Spring 会自动追加语言后缀（如 _zh_CN）
     */
    private static final String MESSAGE_BASENAME = "classpath:i18n/messages";

    /**
     * 配置 MessageSource Bean
     * 
     * 使用 ReloadableResourceBundleMessageSource 实现：
     * - 支持热加载：修改资源文件后无需重启应用
     * - 支持缓存：设置缓存时间减少磁盘 I/O
     * - 支持 UTF-8 编码：确保中文等多字节字符正确显示
     * - 支持参数化消息：使用 {0}, {1} 等占位符传递动态参数
     * 
     * @return MessageSource 实例，用于获取国际化消息
     */
    @Bean
    public MessageSource messageSource() {
        ReloadableResourceBundleMessageSource messageSource = new ReloadableResourceBundleMessageSource();
        // 设置消息资源文件的基础路径，Spring 会自动查找 messages.properties、
        // messages_zh_CN.properties 等文件
        messageSource.setBasename(MESSAGE_BASENAME);
        // 设置默认编码为 UTF-8，确保中文等非 ASCII 字符正确显示
        messageSource.setDefaultEncoding(DEFAULT_ENCODING);
        // 设置缓存时间（秒），在生产环境中减少文件 I/O 开销
        messageSource.setCacheSeconds(CACHE_SECONDS);
        // 设置当找不到对应消息键时是否抛出异常
        // false 表示返回消息键本身作为默认值，避免抛出 NoSuchMessageException
        messageSource.setUseCodeAsDefaultMessage(false);
        // 设置当消息键不存在时是否回退到系统默认 Locale
        // 设置为 false，避免在中文系统环境下请求英文消息时回退到中文
        messageSource.setFallbackToSystemLocale(false);
        return messageSource;
    }

    /**
     * 配置 LocaleContextResolver Bean
     * 
     * 使用 AcceptHeaderLocaleContextResolver 实现：
     * - 从 HTTP 请求的 Accept-Language 头中解析用户语言偏好
     * - 支持语言优先级权重（如 Accept-Language: zh-CN,zh;q=0.9,en;q=0.8）
     * - 当请求头中没有语言偏好时，使用默认语言（英文）
     * 
     * 注意：由于项目使用 Spring WebFlux（响应式），需要使用
     * AcceptHeaderLocaleContextResolver 而非 Servlet 版本的 AcceptHeaderLocaleResolver
     * 
     * @return LocaleContextResolver 实例，用于解析用户语言偏好
     */
    @Bean
    public LocaleContextResolver localeContextResolver() {
        AcceptHeaderLocaleContextResolver localeResolver = new AcceptHeaderLocaleContextResolver();
        // 设置默认语言为英文，当请求头中没有 Accept-Language 时使用
        localeResolver.setDefaultLocale(Locale.ENGLISH);
        // 设置支持的语言列表，只允许英文和简体中文
        // 如果请求的语言不在支持列表中，将回退到默认语言
        localeResolver.setSupportedLocales(List.of(
            Locale.ENGLISH,
            Locale.SIMPLIFIED_CHINESE
        ));
        return localeResolver;
    }
}