package com.weiransoft.woagent.common.utils;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * 国际化工具类
 * 
 * 提供静态方法方便在非 Spring 管理的类或工具类中使用国际化消息。
 * 通过实现 InitializingBean 或构造器注入的方式，在 Spring 容器初始化时
 * 自动注入 MessageSource 实例，之后可通过静态方法直接调用。
 * 
 * 主要功能：
 * 1. 根据消息键获取国际化消息文本
 * 2. 支持参数化消息（使用 {0}, {1} 等占位符）
 * 3. 自动从当前请求上下文中获取 Locale 信息
 * 4. 支持指定 Locale 获取特定语言的消息
 * 5. 当消息键不存在时，返回消息键本身作为默认值
 * 
 * 使用示例：
 * <pre>
 *     // 获取简单消息（自动从请求上下文获取语言）
 *     String msg = I18nUtil.getMessage("agent.created");
 *     
 *     // 获取带参数的消息
 *     String msg = I18nUtil.getMessage("agent.not_found", agentId);
 *     
 *     // 获取指定语言的消息
 *     String msg = I18nUtil.getMessage("swarm.created", Locale.SIMPLIFIED_CHINESE);
 * </pre>
 * 
 * 使用前提：
 * - 需要在 messageSource Bean 初始化之后才能使用
 * - 在 Web 请求线程中可自动获取 Locale，非 Web 线程使用默认 Locale
 * 
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
@Component
public class I18nUtil {

    private static final Logger log = LoggerFactory.getLogger(I18nUtil.class);

    /**
     * 静态 MessageSource 实例
     * 通过构造器注入在 Spring 容器初始化时设置
     */
    private static MessageSource messageSource;

    /**
     * 构造器注入 MessageSource
     * 
     * Spring 容器会在创建此 Bean 时自动注入 MessageSource 实例，
     * 并将其赋值给静态字段，以便静态方法使用。
     * 
     * @param messageSource Spring 国际化的 MessageSource 实例
     */
    public I18nUtil(MessageSource messageSource) {
        I18nUtil.messageSource = messageSource;
        log.info("I18nUtil 初始化完成，MessageSource 已注入");
    }

    /**
     * 获取国际化消息（自动从当前请求上下文获取 Locale）
     * 
     * 从 LocaleContextHolder 中获取当前请求的 Locale 信息，
     * 如果当前不在 Web 请求上下文中，则使用系统默认 Locale。
     * 
     * @param code 消息键，对应 messages.properties 中的键名
     * @param args 消息参数，用于替换消息模板中的 {0}, {1} 等占位符
     * @return 国际化后的消息文本；如果消息键不存在则返回消息键本身
     */
    public static String getMessage(String code, Object... args) {
        return getMessage(code, LocaleContextHolder.getLocale(), args);
    }

    /**
     * 获取指定 Locale 的国际化消息
     * 
     * 根据指定的语言区域获取对应的消息文本。
     * 如果指定的 Locale 没有对应的消息资源文件，会回退到默认语言。
     * 
     * @param code   消息键，对应 messages.properties 中的键名
     * @param locale 目标语言区域，如 Locale.ENGLISH 或 Locale.SIMPLIFIED_CHINESE
     * @param args   消息参数，用于替换消息模板中的 {0}, {1} 等占位符
     * @return 国际化后的消息文本；如果消息键不存在则返回消息键本身
     */
    public static String getMessage(String code, Locale locale, Object... args) {
        // 如果 MessageSource 尚未初始化（可能在 Spring 容器启动前调用），返回消息键
        if (messageSource == null) {
            log.warn("MessageSource 尚未初始化，返回消息键: {}", code);
            return code;
        }

        // 如果 locale 为 null，使用默认 Locale
        Locale targetLocale = (locale != null) ? locale : Locale.getDefault();

        try {
            // 调用 MessageSource 获取消息，如果找不到对应键则返回消息键本身作为默认值
            return messageSource.getMessage(code, args, code, targetLocale);
        } catch (Exception e) {
            // 发生异常时记录日志并返回消息键，确保不会因国际化问题导致业务中断
            log.error("获取国际化消息失败，code={}, locale={}", code, targetLocale, e);
            return code;
        }
    }

    /**
     * 获取国际化消息（使用默认 Locale）
     * 
     * 适用于非 Web 请求上下文场景，使用系统默认语言。
     * 
     * @param code 消息键，对应 messages.properties 中的键名
     * @param args 消息参数，用于替换消息模板中的 {0}, {1} 等占位符
     * @return 国际化后的消息文本；如果消息键不存在则返回消息键本身
     */
    public static String getMessageWithDefaultLocale(String code, Object... args) {
        return getMessage(code, Locale.getDefault(), args);
    }

    /**
     * 检查 MessageSource 是否已初始化
     * 
     * 用于判断当前是否可以安全调用国际化方法。
     * 在 Spring 容器完全启动前，messageSource 可能为 null。
     * 
     * @return true 表示 MessageSource 已初始化，可以安全使用
     */
    public static boolean isInitialized() {
        return messageSource != null;
    }
}