package com.weiransoft.woagent.core.observability.trace;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 方法追踪注解
 * 用于标记需要追踪的方法
 *
 * 使用示例：
 * ```java
 * @Traced(operationName = "processOrder", recordArgs = true, recordMetrics = true)
 * public Order processOrder(OrderRequest request) { ... }
 * ```
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface Traced {

    /**
     * 操作名称
     * 如果为空，则使用 "类名.方法名"
     */
    String operationName() default "";

    /**
     * 是否记录方法参数
     */
    boolean recordArgs() default false;

    /**
     * 是否记录性能指标
     */
    boolean recordMetrics() default true;
}