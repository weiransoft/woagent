package com.weiransoft.woagent.common.utils;

import java.util.Objects;

/**
 * 字符串工具类
 *
 * 提供常用的字符串处理方法，封装常见的空值检查、格式化等操作。
 * 此类方法均为空安全处理，避免 NullPointerException。
 *
 * 与 Apache Commons Lang StringUtils 的区别：
 * - 本类专注于 WoAgent 项目特定需求
 * - 提供更简洁的 API 设计
 * - 针对项目内部使用优化
 *
 * 使用示例：
 * <pre>
 *     if (StringUtils.isNotEmpty(name)) {
 *         // name 不为空
 *     }
 *
 *     String safe = StringUtils.safeGet(input);
 *     String truncated = StringUtils.truncate(longText, 100);
 * </pre>
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
public class StringUtils {

    /**
     * 检查字符串是否为空
     * @param str 字符串
     * @return 是否为空
     */
    public static boolean isEmpty(String str) {
        return str == null || str.trim().isEmpty();
    }

    /**
     * 检查字符串是否不为空
     * @param str 字符串
     * @return 是否不为空
     */
    public static boolean isNotEmpty(String str) {
        return !isEmpty(str);
    }

    /**
     * 检查字符串是否为空白
     * @param str 字符串
     * @return 是否为空白
     */
    public static boolean isBlank(String str) {
        return str == null || str.trim().isEmpty();
    }

    /**
     * 检查字符串是否不为空白
     * @param str 字符串
     * @return 是否不为空白
     */
    public static boolean isNotBlank(String str) {
        return !isBlank(str);
    }

    /**
     * 安全地获取字符串，避免空指针
     * @param str 字符串
     * @return 安全的字符串
     */
    public static String safeGet(String str) {
        return str == null ? "" : str;
    }

    /**
     * 截断字符串
     * @param str 字符串
     * @param maxLength 最大长度
     * @return 截断后的字符串
     */
    public static String truncate(String str, int maxLength) {
        if (str == null) {
            return null;
        }
        if (str.length() <= maxLength) {
            return str;
        }
        return str.substring(0, maxLength) + "...";
    }

    /**
     * 格式化字符串
     * @param format 格式
     * @param args 参数
     * @return 格式化后的字符串
     */
    public static String format(String format, Object... args) {
        if (format == null) {
            return null;
        }
        if (args == null || args.length == 0) {
            return format;
        }
        return String.format(format, args);
    }
}