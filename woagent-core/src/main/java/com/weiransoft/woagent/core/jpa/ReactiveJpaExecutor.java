package com.weiransoft.woagent.core.jpa;

import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.function.Supplier;

/**
 * 响应式JPA执行器
 * 用于将阻塞式JPA调用包装在弹性线程池中执行，避免阻塞WebFlux的事件循环线程
 */
public class ReactiveJpaExecutor {

    /**
     * 执行阻塞式JPA操作
     * @param supplier 阻塞式操作的供应商
     * @param <T> 操作返回类型
     * @return 包含操作结果的Mono
     */
    public static <T> Mono<T> execute(Supplier<T> supplier) {
        return Mono.fromCallable(() -> supplier.get())
                .subscribeOn(Schedulers.boundedElastic());
    }

    /**
     * 执行无返回值的阻塞式JPA操作
     * @param runnable 阻塞式操作
     * @return 表示操作完成的Mono
     */
    public static Mono<Void> execute(Runnable runnable) {
        return Mono.fromRunnable(runnable)
                .then()
                .subscribeOn(Schedulers.boundedElastic());
    }
}
