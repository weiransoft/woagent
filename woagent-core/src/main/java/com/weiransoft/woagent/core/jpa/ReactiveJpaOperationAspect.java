package com.weiransoft.woagent.core.jpa;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * 响应式JPA操作切面
 * 拦截带有@ReactiveJpaOperation注解的方法，在弹性线程池中执行
 */
@Aspect
@Component
public class ReactiveJpaOperationAspect {

    /**
     * 定义切点：拦截带有@ReactiveJpaOperation注解的方法
     */
    @Pointcut("@annotation(com.weiransoft.woagent.core.jpa.ReactiveJpaOperation)")
    public void reactiveJpaOperation() {
    }

    /**
     * 定义切点：拦截类上带有@ReactiveJpaOperation注解的所有方法
     */
    @Pointcut("@within(com.weiransoft.woagent.core.jpa.ReactiveJpaOperation)")
    public void reactiveJpaOperationOnClass() {
    }

    /**
     * 环绕通知：在弹性线程池中执行JPA操作
     * @param joinPoint 连接点
     * @return 操作结果
     * @throws Throwable 异常
     */
    @Around("reactiveJpaOperation() || reactiveJpaOperationOnClass()")
    public Object aroundReactiveJpaOperation(ProceedingJoinPoint joinPoint) throws Throwable {
        Object result = joinPoint.proceed();
        
        // 如果返回的是Mono，确保它在弹性线程池中执行
        if (result instanceof Mono) {
            return ((Mono<?>) result).subscribeOn(Schedulers.boundedElastic());
        }
        
        // 如果返回的是Flux，确保它在弹性线程池中执行
        if (result instanceof Flux) {
            return ((Flux<?>) result).subscribeOn(Schedulers.boundedElastic());
        }
        
        // 如果返回的不是Mono或Flux，将其包装在Mono中并在弹性线程池中执行
        return Mono.fromCallable(() -> result)
                .subscribeOn(Schedulers.boundedElastic());
    }
}
