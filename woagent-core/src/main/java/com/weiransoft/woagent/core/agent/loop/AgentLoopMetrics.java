package com.weiransoft.woagent.core.agent.loop;

import com.weiransoft.woagent.core.agent.loop.config.AgentLoopProperties;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Gauge;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Agent Loop 监控指标服务
 *
 * 核心职责：收集和记录Agent Loop的运行指标
 *
 * 监控指标：
 * 1. agent_loop_success_rate - Agent Loop成功率
 * 2. agent_loop_duration - Agent Loop执行时长
 * 3. agent_loop_tool_calls - 工具调用计数
 * 4. agent_loop_iterations - 迭代次数分布
 * 5. agent_loop_errors - Agent Loop错误计数
 * 6. agent_loop_fallback_count - 回退到Legacy模式的次数
 *
 * @author woagent
 * @since 2026-04-11
 */
@Component
public class AgentLoopMetrics {

    private static final Logger log = LoggerFactory.getLogger(AgentLoopMetrics.class);

    private static final String METRIC_PREFIX = "woagent.agent.loop.";

    private final MeterRegistry meterRegistry;

    /**
     * 成功执行的Agent Loop计数
     */
    private final Counter successCounter;

    /**
     * 失败执行的Agent Loop计数
     */
    private final Counter failureCounter;

    /**
     * 回退到Legacy模式的计数
     */
    private final Counter fallbackCounter;

    /**
     * 工具调用总计数
     */
    private final Counter toolCallCounter;

    /**
     * 当前活跃的Agent Loop数
     */
    private final AtomicInteger activeLoops = new AtomicInteger(0);

    /**
     * 总迭代次数
     */
    private final AtomicLong totalIterations = new AtomicLong(0);

    /**
     * Agent Loop执行计时器
     */
    private final Timer loopDurationTimer;

    /**
     * 工具调用计时器
     */
    private final Timer toolCallTimer;

    /**
     * 构造函数
     */
    @Autowired
    public AgentLoopMetrics(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;

        this.successCounter = Counter.builder(METRIC_PREFIX + "success")
                .description("Number of successful Agent Loop executions")
                .register(meterRegistry);

        this.failureCounter = Counter.builder(METRIC_PREFIX + "errors")
                .description("Number of failed Agent Loop executions")
                .register(meterRegistry);

        this.fallbackCounter = Counter.builder(METRIC_PREFIX + "fallback")
                .description("Number of fallbacks to legacy mode")
                .register(meterRegistry);

        this.toolCallCounter = Counter.builder(METRIC_PREFIX + "tool_calls")
                .description("Number of tool calls executed")
                .register(meterRegistry);

        this.loopDurationTimer = Timer.builder(METRIC_PREFIX + "duration")
                .description("Agent Loop execution duration")
                .register(meterRegistry);

        this.toolCallTimer = Timer.builder(METRIC_PREFIX + "tool_duration")
                .description("Tool call execution duration")
                .register(meterRegistry);

        Gauge.builder(METRIC_PREFIX + "active", activeLoops, AtomicInteger::get)
                .description("Number of active Agent Loops")
                .register(meterRegistry);

        Gauge.builder(METRIC_PREFIX + "total_iterations", totalIterations, AtomicLong::get)
                .description("Total number of iterations across all Agent Loops")
                .register(meterRegistry);

        log.info("AgentLoopMetrics初始化完成");
    }

    /**
     * 记录成功的Agent Loop执行
     */
    public void recordSuccess() {
        successCounter.increment();
    }

    /**
     * 记录失败的Agent Loop执行
     */
    public void recordFailure() {
        failureCounter.increment();
    }

    /**
     * 记录失败的Agent Loop执行（带原因）
     */
    public void recordFailure(String reason) {
        failureCounter.increment();
        Counter.builder(METRIC_PREFIX + "errors.by_reason")
                .tag("reason", reason)
                .description("Number of failed Agent Loop executions by reason")
                .register(meterRegistry)
                .increment();
    }

    /**
     * 记录回退到Legacy模式
     */
    public void recordFallback() {
        fallbackCounter.increment();
    }

    /**
     * 记录工具调用
     */
    public void recordToolCall() {
        toolCallCounter.increment();
    }

    /**
     * 记录工具调用（带工具名称）
     */
    public void recordToolCall(String toolName) {
        toolCallCounter.increment();
        Counter.builder(METRIC_PREFIX + "tool_calls.by_tool")
                .tag("tool", toolName)
                .description("Number of tool calls by tool name")
                .register(meterRegistry)
                .increment();
    }

    /**
     * 记录Agent Loop执行时长
     */
    public void recordLoopDuration(long durationMs) {
        loopDurationTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    /**
     * 记录工具调用时长
     */
    public void recordToolCallDuration(long durationMs) {
        toolCallTimer.record(durationMs, TimeUnit.MILLISECONDS);
    }

    /**
     * 增加活跃Loop计数
     */
    public void incrementActiveLoops() {
        activeLoops.incrementAndGet();
    }

    /**
     * 减少活跃Loop计数
     */
    public void decrementActiveLoops() {
        activeLoops.decrementAndGet();
    }

    /**
     * 增加迭代次数
     */
    public void addIterations(int count) {
        totalIterations.addAndGet(count);
    }

    /**
     * 获取当前活跃Loop数
     */
    public int getActiveLoopCount() {
        return activeLoops.get();
    }

    /**
     * 获取总迭代次数
     */
    public long getTotalIterations() {
        return totalIterations.get();
    }

    /**
     * 获取成功率（估算）
     */
    public double getSuccessRate() {
        double success = successCounter.count();
        double failure = failureCounter.count();
        double total = success + failure;
        return total > 0 ? success / total : 1.0;
    }

    /**
     * 创建计时器样本
     */
    public Timer.Sample startTimer() {
        return Timer.start(meterRegistry);
    }

    /**
     * 停止计时器并记录Loop时长
     */
    public long stopTimer(Timer.Sample sample) {
        long duration = sample.stop(loopDurationTimer) / 1_000_000;
        return duration;
    }

    /**
     * 获取摘要信息
     */
    public String getSummary() {
        return String.format(
                "AgentLoopMetrics{success=%d, failure=%d, fallback=%d, toolCalls=%d, active=%d, totalIterations=%d}",
                (long) successCounter.count(),
                (long) failureCounter.count(),
                (long) fallbackCounter.count(),
                (long) toolCallCounter.count(),
                activeLoops.get(),
                totalIterations.get()
        );
    }
}