package com.weiransoft.woagent.core.resilience;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * Resilience4j 配置类
 * 配置熔断、限流、重试、超时等机制
 */
@Configuration
public class ResilienceConfig {

    private static final Logger logger = LoggerFactory.getLogger(ResilienceConfig.class);

    /**
     * 熔断器注册表
     * 
     * @return 熔断器注册表
     */
    @Bean
    public CircuitBreakerRegistry circuitBreakerRegistry() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                // 失败率阈值（百分比）
                .failureRateThreshold(50)
                // 慢调用率阈值（百分比）
                .slowCallRateThreshold(50)
                // 慢调用阈值（毫秒）
                .slowCallDurationThreshold(Duration.ofSeconds(3))
                // 滑动窗口大小
                .slidingWindowSize(20)
                // 最小调用次数
                .minimumNumberOfCalls(10)
                // 半开状态允许的调用次数
                .permittedNumberOfCallsInHalfOpenState(5)
                // 等待时长（从打开到半开）
                .waitDurationInOpenState(Duration.ofSeconds(10))
                // 自动从打开到半开
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .build();

        CircuitBreakerRegistry registry = CircuitBreakerRegistry.of(config);
        
        // 添加熔断器状态变化监听器
        registry.circuitBreaker("default").getEventPublisher()
                .onStateTransition(event -> {
                    logger.info("熔断器状态变化: name={}, from={}, to={}", 
                            event.getCircuitBreakerName(), 
                            event.getStateTransition().getFromState(), 
                            event.getStateTransition().getToState());
                })
                .onFailureRateExceeded(event -> {
                    logger.warn("熔断器失败率超限: name={}, failureRate={}%", 
                            event.getCircuitBreakerName(), 
                            event.getFailureRate());
                })
                .onSlowCallRateExceeded(event -> {
                    logger.warn("熔断器慢调用率超限: name={}, slowCallRate={}%", 
                            event.getCircuitBreakerName(), 
                            event.getSlowCallRate());
                })
                .onCallNotPermitted(event -> {
                    logger.warn("熔断器拒绝调用: name={}", event.getCircuitBreakerName());
                });

        return registry;
    }

    /**
     * 限流器注册表
     * 
     * @return 限流器注册表
     */
    @Bean
    public RateLimiterRegistry rateLimiterRegistry() {
        RateLimiterConfig config = RateLimiterConfig.custom()
                // 限制刷新周期
                .limitRefreshPeriod(Duration.ofSeconds(1))
                // 周期内限制次数
                .limitForPeriod(100)
                // 超时时间
                .timeoutDuration(Duration.ofSeconds(5))
                .build();

        RateLimiterRegistry registry = RateLimiterRegistry.of(config);
        
        // 添加限流器事件监听器
        registry.rateLimiter("default").getEventPublisher()
                .onFailure(event -> {
                    logger.warn("限流器拒绝请求: name={}", event.getRateLimiterName());
                });

        return registry;
    }

    /**
     * 重试器注册表
     * 
     * @return 重试器注册表
     */
    @Bean
    public RetryRegistry retryRegistry() {
        RetryConfig config = RetryConfig.custom()
                // 最大重试次数
                .maxAttempts(3)
                // 间隔函数（指数退避）
                .intervalFunction(io.github.resilience4j.core.IntervalFunction.ofExponentialBackoff(1000, 2))
                // 重试异常
                .retryExceptions(Exception.class)
                // 忽略异常
                .ignoreExceptions(IllegalArgumentException.class)
                .build();

        RetryRegistry registry = RetryRegistry.of(config);
        
        // 添加重试器事件监听器
        registry.retry("default").getEventPublisher()
                .onRetry(event -> {
                    logger.info("重试: name={}, attempt={}, exception={}", 
                            event.getName(), 
                            event.getNumberOfRetryAttempts(), 
                            event.getLastThrowable().getMessage());
                })
                .onSuccess(event -> {
                    logger.info("重试成功: name={}, attempts={}", 
                            event.getName(), 
                            event.getNumberOfRetryAttempts());
                })
                .onError(event -> {
                    logger.error("重试失败: name={}, attempts={}, exception={}", 
                            event.getName(), 
                            event.getNumberOfRetryAttempts(), 
                            event.getLastThrowable().getMessage());
                });

        return registry;
    }

    /**
     * 超时器注册表
     * 
     * @return 超时器注册表
     */
    @Bean
    public TimeLimiterRegistry timeLimiterRegistry() {
        TimeLimiterConfig config = TimeLimiterConfig.custom()
                // 超时时间
                .timeoutDuration(Duration.ofSeconds(5))
                // 是否取消运行中的任务
                .cancelRunningFuture(true)
                .build();

        return TimeLimiterRegistry.of(config);
    }

    /**
     * 获取熔断器
     * 
     * @param name 熔断器名称
     * @return 熔断器
     */
    public CircuitBreaker getCircuitBreaker(String name) {
        return circuitBreakerRegistry().circuitBreaker(name);
    }

    /**
     * 获取限流器
     * 
     * @param name 限流器名称
     * @return 限流器
     */
    public RateLimiter getRateLimiter(String name) {
        return rateLimiterRegistry().rateLimiter(name);
    }

    /**
     * 获取重试器
     * 
     * @param name 重试器名称
     * @return 重试器
     */
    public Retry getRetry(String name) {
        return retryRegistry().retry(name);
    }

    /**
     * 获取超时器
     * 
     * @param name 超时器名称
     * @return 超时器
     */
    public TimeLimiter getTimeLimiter(String name) {
        return timeLimiterRegistry().timeLimiter(name);
    }
}
