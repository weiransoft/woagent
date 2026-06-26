package com.weiransoft.woagent.business.tools.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 工具自动注册注解
 * 使用此注解标记的工具类会在应用启动时自动注册到工具注册表
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface RegisterTool {

    /**
     * 工具名称
     * @return 工具名称
     */
    String name() default "";

    /**
     * 工具描述
     * @return 工具描述
     */
    String description() default "";

    /**
     * 工具版本
     * @return 工具版本
     */
    String version() default "1.0.0";

    /**
     * 工具类别
     * @return 工具类别
     */
    String category() default "general";

    /**
     * 是否危险工具
     * @return 是否危险
     */
    boolean dangerous() default false;

    /**
     * 超时时间（毫秒）
     * @return 超时时间
     */
    long timeoutMs() default 30000;

    /**
     * 优先级
     * @return 优先级
     */
    int priority() default 0;
}
