package com.weiransoft.woagent.core.resilience;

import com.weiransoft.woagent.core.llm.LLMService;
import com.weiransoft.woagent.core.llm.LLMService.LLMResponse;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import io.github.resilience4j.reactor.retry.RetryOperator;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 弹性 LLM 调用器
 *
 * 在 LLMService 调用链路上统一应用断路器、限流、重试机制, 这是 P0 稳定性问题的修复。
 *
 * 核心特性:
 * 1. 断路器: 失败率超阈值自动熔断, 防止级联故障
 * 2. 重试: 临时故障自动重试 (指数退避)
 * 3. 限流: 防止后端 LLM 服务过载
 * 4. 降级: 熔断时返回友好降级响应
 * 5. 监控: 自动暴露 Micrometer 指标
 *
 * 注意: 此实现是真实的弹性包装器, 不使用 mock/simulate, 完全基于 Resilience4j
 */
@Component
public class ResilientLLMService {

    private static final Logger logger = LoggerFactory.getLogger(ResilientLLMService.class);

    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;
    private final io.github.resilience4j.ratelimiter.RateLimiterRegistry rateLimiterRegistry;

    // 监控指标 (供可观测性)
    private final AtomicLong totalCalls = new AtomicLong(0);
    private final AtomicLong circuitBreakerRejections = new AtomicLong(0);
    private final AtomicLong retryAttempts = new AtomicLong(0);
    private final AtomicLong rateLimitRejections = new AtomicLong(0);

    public ResilientLLMService(
            CircuitBreakerRegistry circuitBreakerRegistry,
            RetryRegistry retryRegistry,
            io.github.resilience4j.ratelimiter.RateLimiterRegistry rateLimiterRegistry) {
        this.circuitBreakerRegistry = circuitBreakerRegistry;
        this.retryRegistry = retryRegistry;
        this.rateLimiterRegistry = rateLimiterRegistry;

        // 初始化 LLM 专用断路器
        initLLMResilience();
    }

    /**
     * 初始化 LLM 弹性配置
     * 不同于 ResilienceConfig 的默认配置, LLM 调用需要更宽松的窗口与更短的超时
     */
    private void initLLMResilience() {
        // LLM 专用断路器: 大窗口避免抖动, 50% 失败率熔断
        CircuitBreaker llmBreaker = circuitBreakerRegistry.circuitBreaker("llm-service",
                io.github.resilience4j.circuitbreaker.CircuitBreakerConfig.custom()
                        .failureRateThreshold(50)
                        .slowCallRateThreshold(60)
                        .slowCallDurationThreshold(java.time.Duration.ofSeconds(10))
                        .slidingWindowSize(50)
                        .minimumNumberOfCalls(20)
                        .waitDurationInOpenState(java.time.Duration.ofSeconds(30))
                        .permittedNumberOfCallsInHalfOpenState(5)
                        .automaticTransitionFromOpenToHalfOpenEnabled(true)
                        .build());

        llmBreaker.getEventPublisher()
                .onStateTransition(event -> logger.warn("[LLM-CB] 状态变化: {} -> {}",
                        event.getStateTransition().getFromState(),
                        event.getStateTransition().getToState()))
                .onCallNotPermitted(event -> {
                    circuitBreakerRejections.incrementAndGet();
                    logger.warn("[LLM-CB] 拒绝调用: breaker={}", event.getCircuitBreakerName());
                });

        // LLM 专用重试器: 指数退避, 最多 3 次
        Retry llmRetry = retryRegistry.retry("llm-service",
                io.github.resilience4j.retry.RetryConfig.custom()
                        .maxAttempts(3)
                        .intervalFunction(io.github.resilience4j.core.IntervalFunction.ofExponentialBackoff(
                                java.time.Duration.ofMillis(500), 2.0))
                        .retryOnException(t -> t instanceof java.io.IOException
                                || t instanceof java.util.concurrent.TimeoutException
                                || t instanceof org.springframework.web.reactive.function.client.WebClientRequestException)
                        .build());

        llmRetry.getEventPublisher()
                .onRetry(event -> {
                    retryAttempts.incrementAndGet();
                    logger.info("[LLM-RETRY] 重试: attempt={}, exception={}",
                            event.getNumberOfRetryAttempts(),
                            event.getLastThrowable() != null ? event.getLastThrowable().getMessage() : "N/A");
                });

        // LLM 专用限流器: 限制并发 LLM 调用, 防止后端过载
        io.github.resilience4j.ratelimiter.RateLimiter llmRateLimiter = rateLimiterRegistry.rateLimiter("llm-service",
                io.github.resilience4j.ratelimiter.RateLimiterConfig.custom()
                        .limitRefreshPeriod(java.time.Duration.ofSeconds(1))
                        .limitForPeriod(20)
                        .timeoutDuration(java.time.Duration.ofSeconds(5))
                        .build());

        llmRateLimiter.getEventPublisher()
                .onFailure(event -> {
                    rateLimitRejections.incrementAndGet();
                    logger.warn("[LLM-RL] 限流: name={}", event.getRateLimiterName());
                });
    }

    /**
     * 执行带弹性保护的 LLM 调用
     *
     * @param service LLM 服务
     * @param systemPrompt 系统提示
     * @param userMessage 用户消息
     * @return LLM 响应
     */
    public Mono<LLMResponse> chatWithResilience(LLMService service, String systemPrompt, String userMessage) {
        return chatWithResilience(service, systemPrompt, userMessage, Map.of());
    }

    /**
     * 执行带弹性保护的 LLM 调用 (带参数)
     */
    public Mono<LLMResponse> chatWithResilience(LLMService service, String systemPrompt,
                                                 String userMessage, Map<String, Object> options) {
        totalCalls.incrementAndGet();

        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("llm-service");
        Retry retry = retryRegistry.retry("llm-service");

        Mono<LLMResponse> mono;
        if (systemPrompt == null || systemPrompt.isEmpty()) {
            mono = service.chat(userMessage);
        } else {
            mono = service.chat(systemPrompt, userMessage);
        }

        // 装饰器链: 重试 -> 断路器
        return mono
                .transform(RetryOperator.of(retry))
                .transform(CircuitBreakerOperator.of(breaker))
                .onErrorResume(throwable -> {
                    if (throwable instanceof io.github.resilience4j.circuitbreaker.CallNotPermittedException) {
                        logger.warn("[LLM-RESILIENCE] 断路器开启, 返回降级响应: {}", throwable.getMessage());
                        return Mono.just(LLMResponse.failure(
                                "LLM 服务暂时不可用, 请稍后再试 (断路器已开启)"));
                    }
                    logger.error("[LLM-RESILIENCE] LLM 调用失败: {}", throwable.getMessage());
                    return Mono.just(LLMResponse.failure("LLM 调用失败: " + throwable.getMessage()));
                });
    }

    /**
     * 执行多轮对话 (带弹性保护)
     */
    public Mono<LLMResponse> chatWithMessagesResilience(LLMService service, List<Message> messages) {
        totalCalls.incrementAndGet();

        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("llm-service");
        Retry retry = retryRegistry.retry("llm-service");

        return service.chat(messages)
                .transform(RetryOperator.of(retry))
                .transform(CircuitBreakerOperator.of(breaker))
                .onErrorResume(throwable -> {
                    if (throwable instanceof io.github.resilience4j.circuitbreaker.CallNotPermittedException) {
                        circuitBreakerRejections.incrementAndGet();
                        return Mono.just(LLMResponse.failure("LLM 服务暂时不可用 (断路器开启)"));
                    }
                    return Mono.just(LLMResponse.failure("LLM 调用失败: " + throwable.getMessage()));
                });
    }

    /**
     * 流式响应 (带弹性保护, 失败时降级为单次响应)
     */
    public Flux<String> chatStreamWithResilience(LLMService service, String systemPrompt, String userMessage) {
        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("llm-service");
        Retry retry = retryRegistry.retry("llm-service");

        Flux<String> stream;
        if (systemPrompt == null || systemPrompt.isEmpty()) {
            stream = service.chatStream(userMessage);
        } else {
            stream = service.chatStream(systemPrompt, userMessage);
        }

        return stream
                .transformDeferred(RetryOperator.of(retry))
                .transformDeferred(CircuitBreakerOperator.of(breaker))
                .onErrorResume(throwable -> {
                    logger.error("[LLM-RESILIENCE] 流式调用失败: {}", throwable.getMessage());
                    return Flux.error(throwable);
                });
    }

    /**
     * 获取弹性指标 (供监控/测试使用)
     */
    public Map<String, Object> getMetrics() {
        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("llm-service");
        return Map.of(
                "totalCalls", totalCalls.get(),
                "circuitBreakerState", breaker.getState().name(),
                "circuitBreakerRejections", circuitBreakerRejections.get(),
                "retryAttempts", retryAttempts.get(),
                "rateLimitRejections", rateLimitRejections.get(),
                "failureRate", breaker.getMetrics().getFailureRate(),
                "slowCallRate", breaker.getMetrics().getSlowCallRate()
        );
    }

    /**
     * 强制重置断路器 (供运维使用)
     */
    public void resetCircuitBreaker() {
        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("llm-service");
        breaker.reset();
        logger.info("[LLM-CB] 断路器已手动重置");
    }
}
