package com.weiransoft.woagent.common.utils;

import java.util.Collection;
import java.util.Map;

/**
 * 集合工具类
 *
 * 提供常用的集合处理方法，封装常见的空值检查、大小计算等操作。
 * 此类方法均为空安全处理，避免 NullPointerException。
 *
 * 设计原则：
 * - 空安全：所有方法都处理 null 参数，返回安全的结果
 * - 简洁：方法命名直观，一看就懂
 * - 统一：与 StringUtils 保持一致的命名风格
 *
 * 使用示例：
 * <pre>
 *     if (CollectionUtils.isNotEmpty(list)) {
 *         // list 不为空
 *     }
 *
 *     int size = CollectionUtils.size(collection);
 * </pre>
 *
 * @author woagent
 * @version 1.0
 * @since 2024-01-01
 */
public class CollectionUtils {

    /**
     * 检查集合是否为空
     * @param collection 集合
     * @return 是否为空
     */
    public static boolean isEmpty(Collection<?> collection) {
        return collection == null || collection.isEmpty();
    }

    /**
     * 检查集合是否不为空
     * @param collection 集合
     * @return 是否不为空
     */
    public static boolean isNotEmpty(Collection<?> collection) {
        return !isEmpty(collection);
    }

    /**
     * 检查 Map 是否为空
     * @param map Map
     * @return 是否为空
     */
    public static boolean isEmpty(Map<?, ?> map) {
        return map == null || map.isEmpty();
    }

    /**
     * 检查 Map 是否不为空
     * @param map Map
     * @return 是否不为空
     */
    public static boolean isNotEmpty(Map<?, ?> map) {
        return !isEmpty(map);
    }

    /**
     * 获取集合大小
     * @param collection 集合
     * @return 集合大小
     */
    public static int size(Collection<?> collection) {
        return collection == null ? 0 : collection.size();
    }

    /**
     * 获取 Map 大小
     * @param map Map
     * @return Map 大小
     */
    public static int size(Map<?, ?> map) {
        return map == null ? 0 : map.size();
    }
}