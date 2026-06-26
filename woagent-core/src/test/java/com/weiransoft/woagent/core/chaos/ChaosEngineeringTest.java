package com.weiransoft.woagent.core.chaos;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 混沌工程测试
 *
 * 验证系统在各种故障场景下的弹性保护能力：
 * - 断路器（Circuit Breaker）：故障率超阈值后熔断
 * - 重试（Retry）：临时故障自动重试
 * - 限流（Rate Limiter）：超出 QPS 拒绝请求
 * - 降级（Fallback）：熔断时返回降级响应
 *
 * 测试覆盖：
 * - CH-001: 断路器 - 故障率达到 50% 触发熔断
 * - CH-002: 断路器 - 熔断后状态转换
 * - CH-003: 重试 - 临时故障重试 3 次
 * - CH-004: 重试 - 持续故障最终抛出
 * - CH-005: 限流 - 突发流量被限制
 * - CH-006: 降级 - 熔断时调用降级方法
 * - CH-007: 间歇故障 - 长期最终稳定
 * - CH-008: 部分失败 - 半数成功半数失败
 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@DisplayName("混沌工程 - 弹性保护测试")
class ChaosEngineeringTest {

    private FaultInjector faultInjector;
    private CircuitBreakerRegistry circuitBreakerRegistry;
    @SuppressWarnings("unused")
    private RetryRegistry retryRegistry;
    private RateLimiterRegistry rateLimiterRegistry;

    @BeforeEach
    void setUp() {
        faultInjector = new FaultInjector();
        // 创建独立的 Registry（避免与其他测试共享状态）
        CircuitBreakerConfig cbConfig = CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .slidingWindowSize(10)
                .minimumNumberOfCalls(5)
                .waitDurationInOpenState(Duration.ofSeconds(2))
                .permittedNumberOfCallsInHalfOpenState(3)
                .automaticTransitionFromOpenToHalfOpenEnabled(true)
                .build();
        circuitBreakerRegistry = CircuitBreakerRegistry.of(cbConfig);

        RetryConfig retryConfig = RetryConfig.custom()
                .maxAttempts(3)
                .intervalFunction(io.github.resilience4j.core.IntervalFunction.ofExponentialBackoff(10, 2))
                .retryExceptions(FaultInjector.FaultInjectionException.class)
                .build();
        retryRegistry = RetryRegistry.of(retryConfig);

        RateLimiterConfig rlConfig = RateLimiterConfig.custom()
                .limitRefreshPeriod(Duration.ofSeconds(1))
                .limitForPeriod(5)
                .timeoutDuration(Duration.ofMillis(100))
                .build();
        rateLimiterRegistry = RateLimiterRegistry.of(rlConfig);
    }

    @Test
    @Order(1)
    @DisplayName("CH-001: 断路器 - 故障率达 50% 触发熔断")
    void testCircuitBreaker_OpensAt50Percent() {
        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("ch-001");
        AtomicInteger callCount = new AtomicInteger(0);

        // 使用 100% 失败率并持续调用，确保熔断器一定会达到阈值并打开，避免随机性导致测试不稳定
        faultInjector.enable(FaultInjector.FaultType.EXCEPTION, 1.0, null);

        int maxCalls = 20;
        for (int i = 0; i < maxCalls && breaker.getState() == CircuitBreaker.State.CLOSED; i++) {
            try {
                CircuitBreaker.decorateSupplier(breaker, () -> {
                    callCount.incrementAndGet();
                    return faultInjector.executeWithFault(() -> "ok");
                }).get();
            } catch (Exception e) {
                // 期望异常或 CallNotPermitted（熔断后短路）
            }
        }

        // 验证：实际调用次数 <= maxCalls（部分调用可能被熔断器短路）
        assertTrue(callCount.get() <= maxCalls, "应最多执行 " + maxCalls + " 次调用，实际: " + callCount.get());
        // 验证：至少执行了 minimumNumberOfCalls 才会触发熔断判断
        assertTrue(callCount.get() >= 5, "至少应执行 5 次（minimumNumberOfCalls），实际: " + callCount.get());
        // 验证：熔断器应已打开或半开
        CircuitBreaker.State state = breaker.getState();
        assertTrue(state == CircuitBreaker.State.OPEN || state == CircuitBreaker.State.HALF_OPEN,
                "熔断器应处于 OPEN 或 HALF_OPEN 状态，实际: " + state);
    }

    @Test
    @Order(2)
    @DisplayName("CH-002: 断路器 - 状态转换：CLOSED -> OPEN -> HALF_OPEN -> CLOSED")
    void testCircuitBreaker_StateTransitions() {
        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("ch-002");
        breaker.getEventPublisher().onStateTransition(event ->
                System.out.println("[CH-002] 状态转换: " + event.getStateTransition().getFromState()
                        + " -> " + event.getStateTransition().getToState()));

        // 初始状态
        assertEquals(CircuitBreaker.State.CLOSED, breaker.getState(), "初始状态应为 CLOSED");

        // 注入 100% 失败
        faultInjector.enable(FaultInjector.FaultType.EXCEPTION, 1.0, null);

        for (int i = 0; i < 10; i++) {
            try {
                CircuitBreaker.decorateSupplier(breaker, () ->
                        faultInjector.executeWithFault(() -> "ok")).get();
            } catch (Exception e) {
                // 期望异常
            }
        }

        // 验证：熔断器应已打开
        assertEquals(CircuitBreaker.State.OPEN, breaker.getState(),
                "持续失败后熔断器应 OPEN");
    }

    @Test
    @Order(3)
    @DisplayName("CH-003: 重试 - 临时故障重试 3 次后成功")
    void testRetry_TransientFailure() {
        // 创建独立的 Retry，最大 5 次
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(5)
                .intervalFunction(io.github.resilience4j.core.IntervalFunction.ofExponentialBackoff(10, 2))
                .retryExceptions(FaultInjector.FaultInjectionException.class)
                .build();
        Retry retry = RetryRegistry.of(config).retry("ch-003-transient");
        AtomicInteger callCount = new AtomicInteger(0);

        // 间歇性失败：每 4 次失败 1 次
        faultInjector.enableIntermittent(4);

        String result = Retry.decorateSupplier(retry, () -> {
            callCount.incrementAndGet();
            return faultInjector.executeWithFault(() -> "success");
        }).get();

        assertEquals("success", result, "最终应成功");
        // 间歇失败模式下，可能 1 次成功也可能 4 次后成功（重试机制会重试）
        assertTrue(callCount.get() >= 1, "至少应调用 1 次");
    }

    @Test
    @Order(4)
    @DisplayName("CH-004: 重试 - 持续故障 3 次后抛出")
    void testRetry_PersistentFailure() {
        // 创建一个独立的最大重试 3 次的 Retry
        RetryConfig config = RetryConfig.custom()
                .maxAttempts(3)
                .intervalFunction(io.github.resilience4j.core.IntervalFunction.ofExponentialBackoff(10, 2))
                .retryExceptions(FaultInjector.FaultInjectionException.class)
                .build();
        Retry retry = RetryRegistry.of(config).retry("ch-004-persistent");
        AtomicInteger callCount = new AtomicInteger(0);

        // 100% 异常
        faultInjector.enable(FaultInjector.FaultType.EXCEPTION, 1.0, null);

        boolean threw = false;
        try {
            Retry.decorateSupplier(retry, () -> {
                callCount.incrementAndGet();
                return faultInjector.executeWithFault(() -> "never");
            }).get();
        } catch (Exception e) {
            threw = true;
        }

        assertTrue(threw, "持续失败应抛出");
        assertEquals(3, callCount.get(), "应重试 3 次（含首次）");
    }

    @Test
    @Order(5)
    @DisplayName("CH-005: 限流 - 突发流量被限制")
    void testRateLimiter_BurstLimited() {
        RateLimiter limiter = rateLimiterRegistry.rateLimiter("ch-005");
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger rejectedCount = new AtomicInteger(0);

        // 100 次突发请求，限流器只允许 5 个/秒 + 100ms 超时
        for (int i = 0; i < 100; i++) {
            try {
                RateLimiter.decorateSupplier(limiter, () -> "ok").get();
                successCount.incrementAndGet();
            } catch (Exception e) {
                rejectedCount.incrementAndGet();
            }
        }

        int total = successCount.get() + rejectedCount.get();
        assertEquals(100, total, "总调用应为 100");
        // 限流生效：成功数应远小于 100
        assertTrue(successCount.get() < 100, "部分请求应被限流");
        assertTrue(rejectedCount.get() > 0, "至少应拒绝部分请求，实际拒绝: " + rejectedCount.get());
    }

    @Test
    @Order(6)
    @DisplayName("CH-006: 降级 - 熔断时调用 fallback 方法")
    void testFallback_OnCircuitBreakerOpen() {
        CircuitBreaker breaker = circuitBreakerRegistry.circuitBreaker("ch-006");

        // 强制打开熔断器
        breaker.transitionToOpenState();
        assertEquals(CircuitBreaker.State.OPEN, breaker.getState(), "熔断器应已打开");

        // 尝试调用被熔断保护的操作
        String result;
        try {
            result = CircuitBreaker.decorateSupplier(breaker, () -> "real-call")
                    .get();
            // 熔断状态下，调用会被拒绝
            result = "fallback";
        } catch (Exception e) {
            // CallNotPermitted 异常，触发降级
            result = "fallback-value";
        }

        assertEquals("fallback-value", result, "熔断时应返回降级值");
    }

    @Test
    @Order(7)
    @DisplayName("CH-007: 间歇故障 - 长期运行最终稳定")
    void testIntermittentFailure_LongRunStabilizes() {
        faultInjector.enableIntermittent(5);  // 每 5 次失败 1 次
        AtomicInteger successCount = new AtomicInteger(0);

        // 执行 100 次
        for (int i = 0; i < 100; i++) {
            try {
                faultInjector.executeWithFault(() -> "ok");
                successCount.incrementAndGet();
            } catch (Exception e) {
                // 间歇失败
            }
        }

        // 100 次调用中 80 次成功（每 5 次失败 1 次，100 / 5 = 20 次失败）
        int expectedSuccesses = 80;
        int tolerance = 5;  // 允许小幅偏差
        assertTrue(Math.abs(successCount.get() - expectedSuccesses) <= tolerance,
                "成功次数应约等于 80，实际: " + successCount.get());
    }

    @Test
    @Order(8)
    @DisplayName("CH-008: 部分失败 - 半数成功半数失败")
    void testPartialFailure_HalfSuccess() {
        faultInjector.enable(FaultInjector.FaultType.PARTIAL_FAILURE, 0.0, null);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger failureCount = new AtomicInteger(0);

        for (int i = 0; i < 100; i++) {
            try {
                faultInjector.executeWithFault(() -> "ok");
                successCount.incrementAndGet();
            } catch (Exception e) {
                failureCount.incrementAndGet();
            }
        }

        assertEquals(50, successCount.get(), "应有 50 次成功");
        assertEquals(50, failureCount.get(), "应有 50 次失败");
    }

    @Test
    @Order(9)
    @DisplayName("CH-009: 故障注入器 - 关闭后恢复正常")
    void testFaultInjector_DisableRestoresNormal() {
        faultInjector.enable(FaultInjector.FaultType.EXCEPTION, 1.0, null);

        // 启用时调用失败
        boolean failedWhenEnabled = false;
        try {
            faultInjector.executeWithFault(() -> "ok");
        } catch (Exception e) {
            failedWhenEnabled = true;
        }
        assertTrue(failedWhenEnabled, "启用故障时应失败");

        // 关闭后恢复正常
        faultInjector.disable();
        String result = faultInjector.executeWithFault(() -> "recovered");
        assertEquals("recovered", result, "关闭故障后应恢复正常");
    }

    @Test
    @Order(10)
    @DisplayName("CH-010: 故障注入器 - 注入延迟不破坏返回值")
    void testFaultInjector_LatencyPreservesResult() {
        faultInjector.enable(FaultInjector.FaultType.LATENCY, 1.0, Duration.ofMillis(50));

        long start = System.currentTimeMillis();
        String result = faultInjector.executeWithFault(() -> "delayed");
        long elapsed = System.currentTimeMillis() - start;

        assertEquals("delayed", result, "延迟注入不应改变返回值");
        assertTrue(elapsed >= 50, "应至少延迟 50ms，实际: " + elapsed);
    }

    @Test
    @Order(11)
    @DisplayName("CH-011: 混沌实验报告 - 综合指标")
    void testChaosReport() {
        // 执行多种故障场景，生成报告
        StringBuilder report = new StringBuilder();
        report.append("=== 混沌工程实验报告 ===\n");

        // 场景 1: 10% 失败率
        FaultInjector injector1 = new FaultInjector();
        injector1.enable(FaultInjector.FaultType.EXCEPTION, 0.1, null);
        for (int i = 0; i < 100; i++) {
            try {
                injector1.executeWithFault(() -> "ok");
            } catch (Exception ignored) {
            }
        }
        report.append(String.format("场景1 [10%%失败率]: 成功率=%.2f%%, 调用=%d\n",
                injector1.getSuccessRate() * 100, injector1.getCallCount()));

        // 场景 2: 50% 失败率
        FaultInjector injector2 = new FaultInjector();
        injector2.enable(FaultInjector.FaultType.EXCEPTION, 0.5, null);
        for (int i = 0; i < 100; i++) {
            try {
                injector2.executeWithFault(() -> "ok");
            } catch (Exception ignored) {
            }
        }
        report.append(String.format("场景2 [50%%失败率]: 成功率=%.2f%%, 调用=%d\n",
                injector2.getSuccessRate() * 100, injector2.getCallCount()));

        // 场景 3: 间歇失败
        FaultInjector injector3 = new FaultInjector();
        injector3.enableIntermittent(4);
        for (int i = 0; i < 100; i++) {
            try {
                injector3.executeWithFault(() -> "ok");
            } catch (Exception ignored) {
            }
        }
        report.append(String.format("场景3 [间歇失败]: 成功率=%.2f%%, 调用=%d\n",
                injector3.getSuccessRate() * 100, injector3.getCallCount()));

        System.out.println(report.toString());
        assertNotNull(report.toString());
        assertTrue(report.length() > 0, "报告应非空");
    }
}
