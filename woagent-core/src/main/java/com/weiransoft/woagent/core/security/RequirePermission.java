package com.weiransoft.woagent.core.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 权限控制注解
 * 用于标记需要权限检查的方法或类
 * 
 * 使用场景：
 * - 标记需要特定权限才能访问的方法
 * - 支持多权限检查（OR 或 AND 逻辑）
 * - 定义权限检查失败时的处理策略
 * 
 * 示例：
 * <pre>
 * @RequirePermission("soul:read")
 * public Soul getSoul(String soulId) {
 *     return soulManager.getSoul(soulId);
 * }
 * 
 * @RequirePermission(value = {"soul:write", "soul:admin"}, logical = Logical.OR)
 * public void updateSoul(Soul soul) {
 *     soulManager.updateSoul(soul);
 * }
 * </pre>
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePermission {

    /**
     * 需要的权限列表
     * 
     * @return 权限标识符数组
     */
    String[] value();

    /**
     * 权限检查逻辑
     * 默认为 AND，表示需要拥有所有权限
     * 设置为 OR 表示只需要拥有其中一个权限即可
     * 
     * @return 权限检查逻辑
     */
    Logical logical() default Logical.AND;

    /**
     * 权限检查失败时的错误消息
     * 
     * @return 错误消息
     */
    String message() default "权限不足";

    /**
     * 权限检查逻辑枚举
     */
    enum Logical {

        /**
         * AND 逻辑：需要拥有所有权限
         */
        AND,

        /**
         * OR 逻辑：只需要拥有其中一个权限
         */
        OR
    }
}
