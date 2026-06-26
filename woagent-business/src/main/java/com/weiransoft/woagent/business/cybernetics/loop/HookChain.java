package com.weiransoft.woagent.business.cybernetics.loop;

import com.weiransoft.woagent.business.cybernetics.ValidationViolation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Cybernetics 闭环 Hook 责任链
 *
 * 负责：
 * <ol>
 *   <li>注册 / 注销 / 启用 / 禁用 Hook</li>
 *   <li>按 phase 分组排序（同 phase 内按 order 升序）</li>
 *   <li>按阶段触发：单个 Hook 失败被隔离（不影响后续 Hook 和其他阶段）</li>
 *   <li>记录每次执行的耗时、状态、异常到 metrics</li>
 *   <li>支持 abort 短路：某个 Hook abort 后立即返回，不执行后续 Hook</li>
 * </ol>
 *
 * 线程安全：内部使用 EnumMap + CopyOnWriteArrayList，注册的 Hook 在启动时确定，
 * 运行期可热插拔（register / unregister）。
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class HookChain {

    private static final Logger logger = LoggerFactory.getLogger(HookChain.class);

    /** 按 phase 分组的 Hook 列表 */
    private final Map<HookPhase, List<Hook>> hooksByPhase = new EnumMap<>(HookPhase.class);

    /** 循环配置 */
    private final CyberneticsLoopConfig config;

    /** 指标采集器（可为 null） */
    private final CyberneticsMetrics metrics;

    /**
     * 构造函数
     *
     * @param config 循环配置
     * @param metrics 指标采集器（可空）
     */
    @Autowired
    public HookChain(CyberneticsLoopConfig config,
                     @Autowired(required = false) CyberneticsMetrics metrics) {
        this.config = config;
        this.metrics = metrics;
        for (HookPhase phase : HookPhase.values()) {
            hooksByPhase.put(phase, new CopyOnWriteArrayList<>());
        }
        logger.info("HookChain 初始化完成: enabled={}, mode={}",
                config.isEnabled(), config.getMode());
    }

    /**
     * 注册一个 Hook
     */
    public synchronized void register(Hook hook) {
        if (hook == null) {
            return;
        }
        List<Hook> list = hooksByPhase.computeIfAbsent(hook.phase(),
                k -> new CopyOnWriteArrayList<>());
        list.add(hook);
        // 同 phase 内按 order 升序
        list.sort((a, b) -> Integer.compare(a.order(), b.order()));
        logger.info("Hook 注册成功: phase={}, name={}, order={}",
                hook.phase(), hook.name(), hook.order());
    }

    /**
     * 注销一个 Hook
     */
    public synchronized void unregister(Hook hook) {
        if (hook == null) {
            return;
        }
        List<Hook> list = hooksByPhase.get(hook.phase());
        if (list != null) {
            list.remove(hook);
            logger.info("Hook 注销成功: phase={}, name={}", hook.phase(), hook.name());
        }
    }

    /**
     * 注销指定 phase 的所有 Hook
     */
    public synchronized void unregisterAll(HookPhase phase) {
        List<Hook> list = hooksByPhase.get(phase);
        if (list != null) {
            list.clear();
        }
    }

    /**
     * 触发指定阶段
     *
     * @param phase   阶段
     * @param context 共享上下文
     * @return 最终的 HookOutcome（任意 Hook abort 立即返回）
     */
    public HookOutcome executePhase(HookPhase phase, HookContext context) {
        if (context == null) {
            return HookOutcome.continueOk();
        }
        if (!config.isPhaseEnabled(phase)) {
            return HookOutcome.continueOk();
        }
        context.markPhaseStart(phase);

        List<Hook> hooks = hooksByPhase.get(phase);
        if (hooks == null || hooks.isEmpty()) {
            return HookOutcome.continueOk();
        }

        HookOutcome lastOutcome = HookOutcome.continueOk();
        for (Hook hook : hooks) {
            if (hook == null || !hook.isEnabled()) {
                continue;
            }
            long start = System.nanoTime();
            HookOutcome outcome;
            try {
                outcome = hook.execute(context);
            } catch (Throwable t) {
                // 失败隔离：吞掉异常，记录到 metrics 但不影响后续 Hook
                logger.error("Hook 执行异常: phase={}, name={}, error={}",
                        phase, hook.name(), t.getMessage(), t);
                outcome = HookOutcome.failure(t);
            } finally {
                long durMs = (System.nanoTime() - start) / 1_000_000L;
                if (metrics != null) {
                    metrics.recordHookExecution(phase, hook.name(), durMs, lastOutcome.isSuccess());
                }
            }

            lastOutcome = outcome.withDuration(
                    (System.nanoTime() - start) / 1_000_000L);

            if (outcome.isAbort()) {
                logger.warn("Hook 触发 abort: phase={}, name={}, reason={}",
                        phase, hook.name(), outcome.getAbortReason());
                if (metrics != null) {
                    metrics.recordHookAbort(phase, hook.name(), outcome.getAbortReason());
                }
                return lastOutcome;
            }
        }
        return lastOutcome;
    }

    /**
     * 获取指定 phase 的所有 Hook（只读）
     */
    public List<Hook> getHooks(HookPhase phase) {
        List<Hook> list = hooksByPhase.get(phase);
        if (list == null) {
            return Collections.emptyList();
        }
        return Collections.unmodifiableList(list);
    }

    /**
     * 获取所有 Hook 数量
     */
    public int size() {
        int total = 0;
        for (List<Hook> list : hooksByPhase.values()) {
            total += list.size();
        }
        return total;
    }

    /**
     * 列出所有 phase 及其 Hook 数量
     */
    public Map<HookPhase, Integer> phaseStats() {
        Map<HookPhase, Integer> stats = new EnumMap<>(HookPhase.class);
        for (Map.Entry<HookPhase, List<Hook>> e : hooksByPhase.entrySet()) {
            stats.put(e.getKey(), e.getValue() != null ? e.getValue().size() : 0);
        }
        return stats;
    }

    /**
     * 验证链是否就绪
     */
    public List<String> validate() {
        List<String> errors = new ArrayList<>();
        if (config.isEnabled() && size() == 0) {
            errors.add("Cybernetics 已启用但未注册任何 Hook");
        }
        for (Map.Entry<HookPhase, List<Hook>> e : hooksByPhase.entrySet()) {
            int orderSeen = -1;
            for (Hook h : e.getValue()) {
                if (h.order() < orderSeen) {
                    errors.add("Hook 排序错误: phase=" + e.getKey() + ", name=" + h.name());
                }
                orderSeen = h.order();
                if (h.name() == null || h.name().isEmpty()) {
                    errors.add("Hook 名称为空: phase=" + e.getKey());
                }
            }
        }
        return errors;
    }
}
