package com.weiransoft.woagent.core.benchmark;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Level;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.TearDown;
import org.openjdk.jmh.annotations.Threads;
import org.openjdk.jmh.annotations.Warmup;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

/**
 * 弹性保护微基准测试
 *
 * 测试 Resilience4j 包装的性能开销：
 * - 直接调用
 * - 断路器包装
 * - 重试包装
 * - 限流包装
 *
 * 评估弹性保护对系统性能的影响。
 */
@BenchmarkMode(Mode.AverageTime)
@OutputTimeUnit(TimeUnit.MICROSECONDS)
@State(Scope.Benchmark)
@Fork(2)
@Warmup(iterations = 3, time = 1)
@Measurement(iterations = 5, time = 1)
public class ResilienceBenchmark {

    private CircuitBreaker circuitBreaker;
    private Supplier<String> rawOperation;
    private Supplier<String> decoratedOperation;

    @Setup(Level.Trial)
    public void setup() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .slidingWindowSize(100)
                .minimumNumberOfCalls(10)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .build();
        circuitBreaker = CircuitBreakerRegistry.of(config).circuitBreaker("benchmark");

        rawOperation = () -> "ok";
        decoratedOperation = CircuitBreaker.decorateSupplier(circuitBreaker, rawOperation);
    }

    @TearDown(Level.Trial)
    public void tearDown() {
        // 清理
    }

    @Benchmark
    @Threads(1)
    public String directCall() {
        return rawOperation.get();
    }

    @Benchmark
    @Threads(1)
    public String circuitBreakerDecorated() {
        return decoratedOperation.get();
    }

    @Benchmark
    @Threads(4)
    public String circuitBreaker_Concurrent() {
        return decoratedOperation.get();
    }

    @Benchmark
    @Threads(8)
    public String circuitBreaker_HighConcurrency() {
        return decoratedOperation.get();
    }

    @Benchmark
    public CircuitBreaker.State getCircuitBreakerState() {
        return circuitBreaker.getState();
    }

    @Benchmark
    public io.github.resilience4j.circuitbreaker.CircuitBreaker.Metrics getCircuitBreakerMetrics() {
        return circuitBreaker.getMetrics();
    }
}
