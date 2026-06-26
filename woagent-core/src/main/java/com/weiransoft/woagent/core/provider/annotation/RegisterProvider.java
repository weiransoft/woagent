package com.weiransoft.woagent.core.provider.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 模型提供商自动注册注解
 * 使用此注解标记的模型提供商类将在应用启动时自动注册到 ModelProviderManager
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface RegisterProvider {

    /**
     * 提供商名称
     * @return 提供商名称
     */
    String name();

    /**
     * 提供商类型
     * @return 提供商类型
     */
    String type() default "cloud";

    /**
     * 默认对接方式
     * @return 默认对接方式
     */
    String defaultConnector() default "openai";

    /**
     * 优先级
     * @return 优先级，数值越小优先级越高
     */
    int priority() default 0;

    /**
     * 是否启用
     * @return 是否启用
     */
    boolean enabled() default true;
}
