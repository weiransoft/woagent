package com.weiransoft.woagent.business.cybernetics.loop;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Cybernetics 闭环指标采集器
 *
 * 轻量级指标采集，兼容 Micrometer 但不强制依赖。
 * 提供基础计数器、计时器、仪表盘数据，供 Prometheus 抓取。
 *
 * 指标列表（与设计文档 §8.1 对应）：
 * <ul>
 *   <li>woagent_cybernetics_cycles_total</li>
 *   <li>woagent_cybernetics_prompt_updates_total</li>
 *   <li>woagent_cybernetics_rollback_total</li>
 *   <li>woagent_cybernetics_success_rate</li>
 *   <li>woagent_cybernetics_hook_duration_ms</li>
 *   <li>...</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class CyberneticsMetrics {

    private static final Logger logger = LoggerFactory.getLogger(CyberneticsMetrics.class);

    /** 闭环总次数（含成功/失败/超时） */
    private final AtomicLong cyclesTotal = new AtomicLong(0);

    /** 闭环成功次数 */
    private final AtomicLong cyclesSuccess = new AtomicLong(0);

    /** 闭环失败次数 */
    private final AtomicLong cyclesFailure = new AtomicLong(0);

    /** 闭环超时次数 */
    private final AtomicLong cyclesTimeout = new AtomicLong(0);

    /** Prompt 更新次数 */
    private final AtomicLong promptUpdatesTotal = new AtomicLong(0);

    /** 回滚次数（按 reason 索引） */
    private final ConcurrentHashMap<String, AtomicLong> rollbackByReason = new ConcurrentHashMap<>();

    /** Hook 执行次数（按 phase+name 索引） */
    private final ConcurrentHashMap<String, AtomicLong> hookExecutionByKey = new ConcurrentHashMap<>();

    /** Hook 失败次数 */
    private final ConcurrentHashMap<String, AtomicLong> hookFailureByKey = new ConcurrentHashMap<>();

    /** Hook abort 次数（按 reason 索引） */
    private final ConcurrentHashMap<String, AtomicLong> abortByReason = new ConcurrentHashMap<>();

    /** Hook 累计耗时（按 phase+name 索引） */
    private final ConcurrentHashMap<String, AtomicLong> hookDurationSumByKey = new ConcurrentHashMap<>();

    /** 漂移告警次数 */
    private final AtomicLong driftAlertsTotal = new AtomicLong(0);

    /** 调优拒绝次数（按 reason 索引） */
    private final ConcurrentHashMap<String, AtomicLong> tuningRejectionsByReason = new ConcurrentHashMap<>();

    /** 经验池大小（gauge） */
    private final AtomicLong experiencePoolSize = new AtomicLong(0);

    @Autowired
    public CyberneticsMetrics() {
        logger.info("CyberneticsMetrics 初始化完成");
    }

    // ==================== 闭环级别 ====================

    public void recordCycleStart() {
        cyclesTotal.incrementAndGet();
    }

    public void recordCycleSuccess() {
        cyclesSuccess.incrementAndGet();
    }

    public void recordCycleFailure() {
        cyclesFailure.incrementAndGet();
    }

    public void recordCycleTimeout() {
        cyclesTimeout.incrementAndGet();
    }

    public long getCyclesTotal() {
        return cyclesTotal.get();
    }

    public long getCyclesSuccess() {
        return cyclesSuccess.get();
    }

    public long getCyclesFailure() {
        return cyclesFailure.get();
    }

    public long getCyclesTimeout() {
        return cyclesTimeout.get();
    }

    public double getSuccessRate() {
        long total = cyclesTotal.get();
        if (total == 0) return 0.0;
        return (double) cyclesSuccess.get() / total;
    }

    // ==================== Hook 级别 ====================

    public void recordHookExecution(HookPhase phase, String hookName, long durationMs, boolean success) {
        String key = phase.getCode() + ":" + hookName;
        hookExecutionByKey.computeIfAbsent(key, k -> new AtomicLong(0)).incrementAndGet();
        hookDurationSumByKey.computeIfAbsent(key, k -> new AtomicLong(0)).addAndGet(durationMs);
        if (!success) {
            hookFailureByKey.computeIfAbsent(key, k -> new AtomicLong(0)).incrementAndGet();
        }
    }

    public void recordHookAbort(HookPhase phase, String hookName, String reason) {
        String key = reason != null ? reason : "unknown";
        abortByReason.computeIfAbsent(key, k -> new AtomicLong(0)).incrementAndGet();
        logger.warn("Hook abort 记录: phase={}, hook={}, reason={}", phase, hookName, key);
    }

    public long getHookExecutionCount(HookPhase phase, String hookName) {
        AtomicLong v = hookExecutionByKey.get(phase.getCode() + ":" + hookName);
        return v != null ? v.get() : 0L;
    }

    public double getHookAverageDurationMs(HookPhase phase, String hookName) {
        String key = phase.getCode() + ":" + hookName;
        AtomicLong count = hookExecutionByKey.get(key);
        AtomicLong sum = hookDurationSumByKey.get(key);
        if (count == null || sum == null || count.get() == 0) {
            return 0.0;
        }
        return (double) sum.get() / count.get();
    }

    // ==================== Prompt 进化 ====================

    public void recordPromptUpdate(String trigger) {
        promptUpdatesTotal.incrementAndGet();
        logger.info("Prompt 更新: trigger={}", trigger);
    }

    public long getPromptUpdatesTotal() {
        return promptUpdatesTotal.get();
    }

    // ==================== 回滚 ====================

    public void recordRollback(String reason) {
        String key = reason != null ? reason : "unknown";
        rollbackByReason.computeIfAbsent(key, k -> new AtomicLong(0)).incrementAndGet();
        logger.warn("回滚记录: reason={}", key);
    }

    public long getRollbackCount(String reason) {
        AtomicLong v = rollbackByReason.get(reason != null ? reason : "unknown");
        return v != null ? v.get() : 0L;
    }

    public long getRollbackTotal() {
        long total = 0;
        for (AtomicLong v : rollbackByReason.values()) {
            total += v.get();
        }
        return total;
    }

    // ==================== 漂移检测 ====================

    public void recordDriftAlert() {
        driftAlertsTotal.incrementAndGet();
    }

    public long getDriftAlertsTotal() {
        return driftAlertsTotal.get();
    }

    // ==================== 调优拒绝 ====================

    public void recordTuningRejection(String reason) {
        String key = reason != null ? reason : "unknown";
        tuningRejectionsByReason.computeIfAbsent(key, k -> new AtomicLong(0)).incrementAndGet();
    }

    public long getTuningRejectionsCount(String reason) {
        AtomicLong v = tuningRejectionsByReason.get(reason != null ? reason : "unknown");
        return v != null ? v.get() : 0L;
    }

    // ==================== 经验池 ====================

    public void setExperiencePoolSize(long size) {
        experiencePoolSize.set(size);
    }

    public long getExperiencePoolSize() {
        return experiencePoolSize.get();
    }

    // ==================== 综合快照 ====================

    /**
     * 获取所有指标的快照
     */
    public java.util.Map<String, Object> snapshot() {
        java.util.Map<String, Object> snap = new java.util.HashMap<>();
        snap.put("cycles.total", cyclesTotal.get());
        snap.put("cycles.success", cyclesSuccess.get());
        snap.put("cycles.failure", cyclesFailure.get());
        snap.put("cycles.timeout", cyclesTimeout.get());
        snap.put("cycles.success_rate", getSuccessRate());
        snap.put("prompt_updates.total", promptUpdatesTotal.get());
        snap.put("drift_alerts.total", driftAlertsTotal.get());
        snap.put("experience_pool.size", experiencePoolSize.get());
        snap.put("rollback.total", getRollbackTotal());
        return snap;
    }

    /**
     * 重置所有指标（仅测试用）
     */
    public void reset() {
        cyclesTotal.set(0);
        cyclesSuccess.set(0);
        cyclesFailure.set(0);
        cyclesTimeout.set(0);
        promptUpdatesTotal.set(0);
        driftAlertsTotal.set(0);
        experiencePoolSize.set(0);
        rollbackByReason.clear();
        hookExecutionByKey.clear();
        hookFailureByKey.clear();
        abortByReason.clear();
        hookDurationSumByKey.clear();
        tuningRejectionsByReason.clear();
    }
}
