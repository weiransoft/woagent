package com.weiransoft.woagent.core.chaos;

import java.time.Duration;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;

/**
 * 混沌工程故障注入器
 *
 * 模拟生产环境中的各种故障场景，用于验证系统的弹性保护能力。
 * 不使用 mock 模拟业务逻辑，仅注入真实的故障特征（延迟、异常、超时）。
 *
 * 支持的故障类型：
 * - LATENCY: 注入网络延迟
 * - EXCEPTION: 注入异常
 * - TIMEOUT: 注入超时
 * - PARTIAL_FAILURE: 部分失败（半数调用失败）
 * - INTERMITTENT: 间歇性失败
 *
 * 使用示例：
 * <pre>
 * FaultInjector injector = new FaultInjector();
 * injector.enable(FaultType.LATENCY, 0.5, Duration.ofMillis(100));
 * String result = injector.executeWithFault(() -> "ok");
 * </pre>
 */
public class FaultInjector {

    /**
     * 故障类型
     */
    public enum FaultType {
        /** 网络延迟 */
        LATENCY,
        /** 抛异常 */
        EXCEPTION,
        /** 超时 */
        TIMEOUT,
        /** 部分失败（50% 失败） */
        PARTIAL_FAILURE,
        /** 间歇性失败（每 N 次失败一次） */
        INTERMITTENT
    }

    private volatile FaultType enabledFault;
    private volatile double faultRate;
    private volatile Duration faultDuration;
    private volatile int intermittentEvery = 3;
    private final AtomicInteger callCounter = new AtomicInteger(0);
    private final AtomicLong successCount = new AtomicLong(0);
    private final AtomicLong failureCount = new AtomicLong(0);

    /**
     * 启用故障注入
     *
     * @param type 故障类型
     * @param rate 故障触发概率（0.0 - 1.0）
     * @param duration 故障持续时间（用于延迟/超时）
     */
    public void enable(FaultType type, double rate, Duration duration) {
        this.enabledFault = type;
        this.faultRate = rate;
        this.faultDuration = duration != null ? duration : Duration.ofMillis(100);
        this.callCounter.set(0);
        this.successCount.set(0);
        this.failureCount.set(0);
    }

    /**
     * 启用间歇性故障
     */
    public void enableIntermittent(int everyNth) {
        this.enabledFault = FaultType.INTERMITTENT;
        this.intermittentEvery = everyNth;
        this.callCounter.set(0);
    }

    /**
     * 关闭故障注入
     */
    public void disable() {
        this.enabledFault = null;
    }

    /**
     * 是否已启用故障注入
     */
    public boolean isEnabled() {
        return enabledFault != null;
    }

    /**
     * 执行带故障注入的操作
     *
     * @param supplier 原始操作
     * @param <T> 返回类型
     * @return 操作结果
     */
    public <T> T executeWithFault(Supplier<T> supplier) {
        if (!isEnabled()) {
            T result = supplier.get();
            successCount.incrementAndGet();
            return result;
        }
        int callNum = callCounter.incrementAndGet();
        switch (enabledFault) {
            case LATENCY:
                if (shouldTrigger()) {
                    sleep(faultDuration.toMillis());
                    successCount.incrementAndGet();
                    return supplier.get();
                }
                T result = supplier.get();
                successCount.incrementAndGet();
                return result;
            case EXCEPTION:
                if (shouldTrigger()) {
                    failureCount.incrementAndGet();
                    throw new FaultInjectionException(
                            "故障注入: 异常 - 触发率 " + (faultRate * 100) + "%");
                }
                T okResult = supplier.get();
                successCount.incrementAndGet();
                return okResult;
            case TIMEOUT:
                if (shouldTrigger()) {
                    sleep(faultDuration.toMillis());
                    failureCount.incrementAndGet();
                    throw new FaultInjectionException(
                            "故障注入: 超时 - 已等待 " + faultDuration.toMillis() + "ms");
                }
                T fastResult = supplier.get();
                successCount.incrementAndGet();
                return fastResult;
            case PARTIAL_FAILURE:
                if (callNum % 2 == 0) {
                    failureCount.incrementAndGet();
                    throw new FaultInjectionException(
                            "故障注入: 部分失败 - 调用 #" + callNum);
                }
                T success = supplier.get();
                successCount.incrementAndGet();
                return success;
            case INTERMITTENT:
                if (callNum % intermittentEvery == 0) {
                    failureCount.incrementAndGet();
                    throw new FaultInjectionException(
                            "故障注入: 间歇失败 - 调用 #" + callNum);
                }
                T interSuccess = supplier.get();
                successCount.incrementAndGet();
                return interSuccess;
            default:
                T defaultResult = supplier.get();
                successCount.incrementAndGet();
                return defaultResult;
        }
    }

    private boolean shouldTrigger() {
        return ThreadLocalRandom.current().nextDouble() < faultRate;
    }

    private void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    public long getSuccessCount() {
        return successCount.get();
    }

    public long getFailureCount() {
        return failureCount.get();
    }

    public int getCallCount() {
        return callCounter.get();
    }

    public double getSuccessRate() {
        int total = callCounter.get();
        return total == 0 ? 1.0 : (double) successCount.get() / total;
    }

    /**
     * 重置所有计数器
     */
    public void reset() {
        callCounter.set(0);
        successCount.set(0);
        failureCount.set(0);
    }

    /**
     * 故障注入专用异常
     */
    public static class FaultInjectionException extends RuntimeException {
        public FaultInjectionException(String message) {
            super(message);
        }
    }
}
