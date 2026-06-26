package com.weiransoft.woagent.core.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryMXBean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 指标服务
 * 
 * 统一使用 Prometheus 命名规范（小写、下划线分隔）
 * 所有指标名称格式：woagent_xxx_yyy
 */
@Component
public class MetricsService {

    private final MeterRegistry meterRegistry;

    /**
     * 活跃会话数
     */
    private final AtomicInteger activeSessions = new AtomicInteger(0);

    /**
     * 活跃任务数
     */
    private final AtomicInteger activeTasks = new AtomicInteger(0);

    /**
     * JVM 内存 MXBean
     */
    private final MemoryMXBean memoryMXBean;

    /**
     * 构造方法
     * @param meterRegistry 指标注册表
     */
    public MetricsService(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
        this.memoryMXBean = ManagementFactory.getMemoryMXBean();

        // 注册活跃会话数指标
        Gauge.builder("woagent_sessions_active", activeSessions, AtomicInteger::get)
                .description("Number of active sessions")
                .register(meterRegistry);

        // 注册请求计数器
        Counter.builder("woagent_requests_total")
                .description("Total number of requests")
                .register(meterRegistry);

        // 注册错误计数器
        Counter.builder("woagent_errors_total")
                .description("Total number of errors")
                .register(meterRegistry);

        // 注册请求定时器
        Timer.builder("woagent_requests_duration_seconds")
                .description("Request duration in seconds")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);

        // 注册 JVM 内存使用指标
        Gauge.builder("woagent_jvm_memory_used_bytes", memoryMXBean, mem -> (double) mem.getHeapMemoryUsage().getUsed())
                .description("JVM memory used in bytes")
                .register(meterRegistry);

        Gauge.builder("woagent_jvm_memory_committed_bytes", memoryMXBean, mem -> (double) mem.getHeapMemoryUsage().getCommitted())
                .description("JVM memory committed in bytes")
                .register(meterRegistry);

        Gauge.builder("woagent_jvm_memory_max_bytes", memoryMXBean, mem -> (double) mem.getHeapMemoryUsage().getMax())
                .description("JVM memory max in bytes")
                .register(meterRegistry);

        // 注册活跃任务数指标
        Gauge.builder("woagent_active_tasks", activeTasks, AtomicInteger::get)
                .description("Number of active tasks")
                .register(meterRegistry);

        // 注册任务完成计数器
        Counter.builder("woagent_tasks_completed_total")
                .description("Total number of completed tasks")
                .register(meterRegistry);

        // 注册任务失败计数器
        Counter.builder("woagent_tasks_failed_total")
                .description("Total number of failed tasks")
                .register(meterRegistry);

        // 注册 LLM 调用计数器（带 provider 和 status 标签）
        Counter.builder("woagent_llm_calls_total")
                .description("Total number of LLM calls")
                .tag("provider", "unknown")
                .tag("status", "success")
                .register(meterRegistry);

        // 注册 LLM 延迟直方图
        Timer.builder("woagent_llm_latency_seconds")
                .description("LLM call latency in seconds")
                .publishPercentileHistogram()
                .register(meterRegistry);

        // 注册 LLM Token 使用计数器
        Counter.builder("woagent_llm_tokens_total")
                .description("Total number of LLM tokens used")
                .tag("provider", "unknown")
                .tag("type", "prompt")
                .register(meterRegistry);

        // 注册熔断器调用计数器
        Counter.builder("woagent_circuit_breaker_calls_total")
                .description("Total number of circuit breaker calls")
                .tag("state", "closed")
                .tag("outcome", "success")
                .register(meterRegistry);

        // 注册熔断器拒绝计数器
        Counter.builder("woagent_circuit_breaker_rejected_total")
                .description("Total number of circuit breaker rejections")
                .tag("state", "open")
                .register(meterRegistry);

        // 注册重试尝试计数器
        Counter.builder("woagent_retry_attempts_total")
                .description("Total number of retry attempts")
                .tag("outcome", "success")
                .register(meterRegistry);

        // 注册限流拒绝计数器
        Counter.builder("woagent_rate_limiter_rejected_total")
                .description("Total number of rate limiter rejections")
                .register(meterRegistry);

        // 注册成本计数器
        Counter.builder("woagent_cost_total")
                .description("Total cost in CNY")
                .tag("provider", "unknown")
                .tag("model", "unknown")
                .register(meterRegistry);

        // 注册 Prompt Token 计数器
        Counter.builder("woagent_tokens_prompt_total")
                .description("Prompt tokens used")
                .tag("provider", "unknown")
                .tag("model", "unknown")
                .register(meterRegistry);

        // 注册 Completion Token 计数器
        Counter.builder("woagent_tokens_completion_total")
                .description("Completion tokens used")
                .tag("provider", "unknown")
                .tag("model", "unknown")
                .register(meterRegistry);
    }

    /**
     * 增加请求计数
     */
    public void incrementRequestCount() {
        Counter counter = Counter.builder("woagent_requests_total")
                .description("Total number of requests")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 增加错误计数
     */
    public void incrementErrorCount() {
        Counter counter = Counter.builder("woagent_errors_total")
                .description("Total number of errors")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 记录请求时长
     * @param duration 时长（毫秒）
     */
    public void recordRequestDuration(long duration) {
        Timer timer = Timer.builder("woagent_requests_duration_seconds")
                .description("Request duration in seconds")
                .publishPercentiles(0.5, 0.95, 0.99)
                .register(meterRegistry);
        timer.record(duration, java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    /**
     * 增加活跃会话数
     */
    public void incrementActiveSessions() {
        activeSessions.incrementAndGet();
    }

    /**
     * 减少活跃会话数
     */
    public void decrementActiveSessions() {
        activeSessions.decrementAndGet();
    }

    /**
     * 增加活跃任务数
     */
    public void incrementActiveTasks() {
        activeTasks.incrementAndGet();
    }

    /**
     * 减少活跃任务数
     */
    public void decrementActiveTasks() {
        activeTasks.decrementAndGet();
    }

    /**
     * 增加任务完成计数
     */
    public void incrementTasksCompleted() {
        Counter counter = Counter.builder("woagent_tasks_completed_total")
                .description("Total number of completed tasks")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 增加任务失败计数
     */
    public void incrementTasksFailed() {
        Counter counter = Counter.builder("woagent_tasks_failed_total")
                .description("Total number of failed tasks")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 记录 LLM 调用
     * @param provider 提供者
     * @param status 状态（success/error）
     */
    public void recordLlmCall(String provider, String status) {
        Counter counter = Counter.builder("woagent_llm_calls_total")
                .description("Total number of LLM calls")
                .tag("provider", provider != null ? provider : "unknown")
                .tag("status", status != null ? status : "success")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 记录 LLM 延迟
     * @param durationSeconds 延迟（秒）
     */
    public void recordLlmLatency(double durationSeconds) {
        Timer timer = Timer.builder("woagent_llm_latency_seconds")
                .description("LLM call latency in seconds")
                .publishPercentileHistogram()
                .register(meterRegistry);
        timer.record((long) (durationSeconds * 1000), java.util.concurrent.TimeUnit.MILLISECONDS);
    }

    /**
     * 记录 LLM Token 使用
     * @param tokens Token 数量
     * @param provider 提供者
     * @param type 类型（prompt/completion）
     */
    public void recordLlmTokens(int tokens, String provider, String type) {
        Counter counter = Counter.builder("woagent_llm_tokens_total")
                .description("Total number of LLM tokens used")
                .tag("provider", provider != null ? provider : "unknown")
                .tag("type", type != null ? type : "prompt")
                .register(meterRegistry);
        counter.increment(tokens);
    }

    /**
     * 记录熔断器调用
     * @param state 状态（closed/open/half-open）
     * @param outcome 结果（success/failure）
     */
    public void recordCircuitBreakerCall(String state, String outcome) {
        Counter counter = Counter.builder("woagent_circuit_breaker_calls_total")
                .description("Total number of circuit breaker calls")
                .tag("state", state != null ? state : "closed")
                .tag("outcome", outcome != null ? outcome : "success")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 记录熔断器拒绝
     * @param state 状态
     */
    public void recordCircuitBreakerRejected(String state) {
        Counter counter = Counter.builder("woagent_circuit_breaker_rejected_total")
                .description("Total number of circuit breaker rejections")
                .tag("state", state != null ? state : "open")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 记录重试尝试
     * @param outcome 结果（success/failure）
     */
    public void recordRetryAttempt(String outcome) {
        Counter counter = Counter.builder("woagent_retry_attempts_total")
                .description("Total number of retry attempts")
                .tag("outcome", outcome != null ? outcome : "success")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 记录限流拒绝
     */
    public void recordRateLimiterRejected() {
        Counter counter = Counter.builder("woagent_rate_limiter_rejected_total")
                .description("Total number of rate limiter rejections")
                .register(meterRegistry);
        counter.increment();
    }

    /**
     * 记录成本指标
     * @param cost 成本（元）
     * @param provider 提供者
     * @param model 模型
     */
    public void recordCost(double cost, String provider, String model) {
        Counter counter = Counter.builder("woagent_cost_total")
                .description("Total cost in CNY")
                .tag("provider", provider != null ? provider : "unknown")
                .tag("model", model != null ? model : "unknown")
                .register(meterRegistry);
        counter.increment(cost);
    }

    /**
     * 记录令牌使用指标
     * @param promptTokens 输入令牌数
     * @param completionTokens 输出令牌数
     * @param provider 提供者
     * @param model 模型
     */
    public void recordTokenUsage(int promptTokens, int completionTokens, String provider, String model) {
        Counter promptCounter = Counter.builder("woagent_tokens_prompt_total")
                .description("Prompt tokens used")
                .tag("provider", provider != null ? provider : "unknown")
                .tag("model", model != null ? model : "unknown")
                .register(meterRegistry);
        promptCounter.increment(promptTokens);

        Counter completionCounter = Counter.builder("woagent_tokens_completion_total")
                .description("Completion tokens used")
                .tag("provider", provider != null ? provider : "unknown")
                .tag("model", model != null ? model : "unknown")
                .register(meterRegistry);
        completionCounter.increment(completionTokens);
    }

    /**
     * 获取活跃会话数
     * @return 活跃会话数
     */
    public Mono<Integer> getActiveSessions() {
        return Mono.just(activeSessions.get());
    }

    /**
     * 记录自定义指标
     * @param name 指标名称
     * @param value 指标值
     * @param tags 标签
     */
    public void recordMetric(String name, double value, String... tags) {
        Gauge.builder(name, () -> value)
                .tags(tags)
                .register(meterRegistry);
    }

    /**
     * 增加自定义计数器
     * @param name 指标名称
     * @param tags 标签
     */
    public void incrementCounter(String name, String... tags) {
        Counter counter = Counter.builder(name)
                .tags(tags)
                .register(meterRegistry);
        counter.increment();
    }
}