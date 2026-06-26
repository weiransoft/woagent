package com.weiransoft.woagent.core.jpa;

import java.lang.annotation.*;

/**
 * 响应式JPA操作注解
 * 标记需要在弹性线程池中执行的JPA操作方法
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ReactiveJpaOperation {
}
