package com.weiransoft.woagent.business.workflow;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 错误恢复注解
 * 用于标记需要错误恢复处理的方法
 *
 * 使用示例：
 * ```java
 * @ErrorRecoverable(strategy = ErrorStrategy.RETRY, maxRetries = 3)
 * public Order processOrder(OrderRequest request) { ... }
 * ```
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface ErrorRecoverable {

    /**
     * 错误处理策略
     */
    ErrorHandler.ErrorStrategy strategy() default ErrorHandler.ErrorStrategy.RETRY;

    /**
     * 最大重试次数
     */
    int maxRetries() default 3;

    /**
     * 重试延迟（毫秒）
     */
    long retryDelayMs() default 1000;

    /**
     * 降级处理方法名
     */
    String fallbackMethod() default "";
}