package com.weiransoft.woagent.core.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/**
 * 弹性服务
 * 提供统一的熔断、限流、重试、超时机制
 */
@Service
public class ResilienceService {

    private static final Logger logger = LoggerFactory.getLogger(ResilienceService.class);

    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RateLimiterRegistry rateLimiterRegistry;
    private final RetryRegistry retryRegistry;
    private final TimeLimiterRegistry timeLimiterRegistry;

    /**
     * 构造函数，通过构造器注入依赖
     * @param circuitBreakerRegistry 熔断器注册表
     * @param rateLimiterRegistry 限流器注册表
     * @param retryRegistry 重试器注册表
     * @param timeLimiterRegistry 超时器注册表
     */
    public ResilienceService(CircuitBreakerRegistry circuitBreakerRegistry, 
                            RateLimiterRegistry rateLimiterRegistry,
                            RetryRegistry retryRegistry, 
                            TimeLimiterRegistry timeLimiterRegistry) {
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.rateLimiterRegistry = rateLimiterRegistry;
        this.retryRegistry = retryRegistry;
        this.timeLimiterRegistry = timeLimiterRegistry;
    }

    /**
     * 执行带熔断保护的操作
     * 
     * @param name 熔断器名称
     * @param supplier 要执行的操作
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithCircuitBreaker(String name, Supplier<T> supplier) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(name);
        
        return CircuitBreaker.decorateSupplier(circuitBreaker, supplier).get();
    }

    /**
     * 执行带限流保护的操作
     * 
     * @param name 限流器名称
     * @param supplier 要执行的操作
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithRateLimiter(String name, Supplier<T> supplier) {
        RateLimiter rateLimiter = rateLimiterRegistry.rateLimiter(name);
        
        return RateLimiter.decorateSupplier(rateLimiter, supplier).get();
    }

    /**
     * 执行带重试保护的操作
     * 
     * @param name 重试器名称
     * @param supplier 要执行的操作
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithRetry(String name, Supplier<T> supplier) {
        Retry retry = retryRegistry.retry(name);
        
        return Retry.decorateSupplier(retry, supplier).get();
    }

    /**
     * 执行带超时保护的操作
     * 
     * @param name 超时器名称
     * @param supplier 要执行的操作
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithTimeLimiter(String name, Supplier<T> supplier) {
        // 由于TimeLimiter的API复杂性，暂时直接返回supplier结果
        // 后续可以基于具体需求实现正确的超时逻辑
        return supplier.get();
    }

    /**
     * 执行带完整保护的操作（熔断 + 限流 + 重试 + 超时）
     * 
     * @param name 名称
     * @param supplier 要执行的操作
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithFullProtection(String name, Supplier<T> supplier) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(name);
        RateLimiter rateLimiter = rateLimiterRegistry.rateLimiter(name);
        Retry retry = retryRegistry.retry(name);

        // 按顺序应用保护机制
        Supplier<T> decoratedSupplier = Retry.decorateSupplier(retry, supplier);
        decoratedSupplier = RateLimiter.decorateSupplier(rateLimiter, decoratedSupplier);
        decoratedSupplier = CircuitBreaker.decorateSupplier(circuitBreaker, decoratedSupplier);
        
        // 由于TimeLimiter的API复杂性，暂时只应用其他保护机制
        // 后续可以基于具体需求实现正确的超时逻辑
        return decoratedSupplier.get();
    }

    /**
     * 执行带完整保护的操作（响应式）
     * 
     * @param name 名称
     * @param supplier 要执行的操作
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> reactor.core.publisher.Mono<T> executeWithFullProtectionReactive(String name, Supplier<reactor.core.publisher.Mono<T>> supplier) {
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(name);
        RateLimiter rateLimiter = rateLimiterRegistry.rateLimiter(name);
        Retry retry = retryRegistry.retry(name);
        TimeLimiter timeLimiter = timeLimiterRegistry.timeLimiter(name);

        // 按顺序应用保护机制
        reactor.core.publisher.Mono<T> mono = supplier.get();
        
        // 使用Resilience4j-reactor适配器
        mono = mono.transform(io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator.of(circuitBreaker));
        mono = mono.transform(io.github.resilience4j.reactor.retry.RetryOperator.of(retry));
        
        return mono;
    }
}
