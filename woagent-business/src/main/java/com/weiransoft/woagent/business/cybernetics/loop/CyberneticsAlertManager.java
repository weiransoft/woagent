package com.weiransoft.woagent.business.cybernetics.loop;

import com.weiransoft.woagent.business.cybernetics.Severity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Cybernetics 闭环告警管理器
 *
 * 实现：
 * <ol>
 *   <li>告警规则注册与触发</li>
 *   <li>告警去重（同一规则 5 分钟内只告警一次）</li>
 *   <li>告警严重级别分类（INFO / WARNING / CRITICAL）</li>
 *   <li>告警历史记录（最近 1000 条）</li>
 *   <li>告警回调（可扩展为邮件/钉钉/Slack）</li>
 * </ol>
 *
 * 默认告警规则：
 * <ul>
 *   <li>闭环失败率 > 30%</li>
 *   <li>漂移告警次数 > 阈值</li>
 *   <li>经验池膨胀 > maxSize</li>
 *   <li>调优被拒绝次数过多</li>
 *   <li>Hook abort 次数过多</li>
 * </ul>
 *
 * @author WoAgent Team
 * @version 1.0
 * @since 2026-06-12
 */
@Component
public class CyberneticsAlertManager {

    private static final Logger logger = LoggerFactory.getLogger(CyberneticsAlertManager.class);

    /** 告警去重窗口（毫秒） */
    private static final long ALERT_DEDUP_WINDOW_MS = 5L * 60L * 1000L;

    /** 告警历史保留条数 */
    private static final int MAX_ALERT_HISTORY = 1000;

    /** 默认失败率告警阈值 */
    private static final double DEFAULT_FAILURE_RATE_THRESHOLD = 0.3;

    /** 闭环最少统计次数（避免冷启动误报） */
    private static final long MIN_CYCLES_FOR_ALERT = 20;

    private final CyberneticsMetrics metrics;
    private final CyberneticsLoopConfig config;

    /** 告警监听器列表 */
    private final List<AlertListener> listeners = new CopyOnWriteArrayList<>();

    /** 告警历史 */
    private final List<Alert> alertHistory = new CopyOnWriteArrayList<>();

    /** 最后告警时间（key: ruleName） */
    private final Map<String, Instant> lastAlertTime = new ConcurrentHashMap<>();

    @Autowired
    public CyberneticsAlertManager(CyberneticsMetrics metrics, CyberneticsLoopConfig config) {
        this.metrics = metrics;
        this.config = config;
        logger.info("CyberneticsAlertManager 初始化完成, failureRateThreshold={}",
                DEFAULT_FAILURE_RATE_THRESHOLD);
    }

    /**
     * 注册告警监听器
     */
    public void addListener(AlertListener listener) {
        if (listener != null) {
            listeners.add(listener);
        }
    }

    /**
     * 评估所有告警规则（定期调用，如 30 秒一次）
     */
    public List<Alert> evaluateAll() {
        List<Alert> newAlerts = new ArrayList<>();

        newAlerts.addAll(checkFailureRate());
        newAlerts.addAll(checkDriftAlerts());
        newAlerts.addAll(checkExperiencePool());
        newAlerts.addAll(checkTuningRejections());
        newAlerts.addAll(checkHookAborts());

        // 触发告警
        for (Alert alert : newAlerts) {
            fireAlert(alert);
        }

        return newAlerts;
    }

    /**
     * 检查闭环失败率
     */
    private List<Alert> checkFailureRate() {
        List<Alert> alerts = new ArrayList<>();
        long total = metrics.getCyclesTotal();
        if (total < MIN_CYCLES_FOR_ALERT) {
            return alerts;
        }
        long failure = metrics.getCyclesFailure();
        double rate = (double) failure / total;
        if (rate > DEFAULT_FAILURE_RATE_THRESHOLD) {
            String rule = "high_failure_rate";
            if (shouldFire(rule)) {
                alerts.add(new Alert(
                        rule,
                        Severity.CRITICAL,
                        "闭环失败率过高: " + String.format("%.1f%%", rate * 100)
                                + " (失败=" + failure + ", 总数=" + total + ")",
                        Instant.now(),
                        Map.of("rate", rate, "failure", failure, "total", total)
                ));
            }
        }
        return alerts;
    }

    /**
     * 检查漂移告警
     */
    private List<Alert> checkDriftAlerts() {
        List<Alert> alerts = new ArrayList<>();
        long driftAlerts = metrics.getDriftAlertsTotal();
        if (driftAlerts >= 10) {
            String rule = "drift_alerts_high";
            if (shouldFire(rule)) {
                alerts.add(new Alert(
                        rule,
                        Severity.WARNING,
                        "Prompt 漂移告警累积 " + driftAlerts + " 次",
                        Instant.now(),
                        Map.of("driftAlerts", driftAlerts)
                ));
            }
        }
        return alerts;
    }

    /**
     * 检查经验池膨胀
     */
    private List<Alert> checkExperiencePool() {
        List<Alert> alerts = new ArrayList<>();
        long size = metrics.getExperiencePoolSize();
        int maxSize = config.getExperiencePool().getMaxSize();
        if (size >= maxSize) {
            String rule = "experience_pool_full";
            if (shouldFire(rule)) {
                alerts.add(new Alert(
                        rule,
                        Severity.WARNING,
                        "经验池达到上限: " + size + "/" + maxSize,
                        Instant.now(),
                        Map.of("size", size, "maxSize", maxSize)
                ));
            }
        }
        return alerts;
    }

    /**
     * 检查调优拒绝
     */
    private List<Alert> checkTuningRejections() {
        List<Alert> alerts = new ArrayList<>();
        long totalRejections = 0;
        for (String reason : new String[]{"step_has_failure_marker", "tuning_rejected", "drift_exceeded"}) {
            totalRejections += metrics.getTuningRejectionsCount(reason);
        }
        if (totalRejections >= 50) {
            String rule = "tuning_rejections_high";
            if (shouldFire(rule)) {
                alerts.add(new Alert(
                        rule,
                        Severity.WARNING,
                        "调优被拒绝 " + totalRejections + " 次",
                        Instant.now(),
                        Map.of("rejections", totalRejections)
                ));
            }
        }
        return alerts;
    }

    /**
     * 检查 Hook abort
     */
    private List<Alert> checkHookAborts() {
        // 留作扩展 - 后续可以通过 metrics 暴露 abort 次数
        return Collections.emptyList();
    }

    /**
     * 触发告警
     */
    private void fireAlert(Alert alert) {
        if (alert == null) {
            return;
        }
        // 记录历史
        alertHistory.add(0, alert);
        while (alertHistory.size() > MAX_ALERT_HISTORY) {
            alertHistory.remove(alertHistory.size() - 1);
        }
        // 记录最后告警时间
        lastAlertTime.put(alert.getRuleName(), alert.getTriggeredAt());

        // 通知监听器
        for (AlertListener listener : listeners) {
            try {
                listener.onAlert(alert);
            } catch (Exception e) {
                logger.warn("告警监听器执行失败: {}", e.getMessage());
            }
        }
        logger.warn("[告警] rule={}, severity={}, message={}",
                alert.getRuleName(), alert.getSeverity(), alert.getMessage());
    }

    /**
     * 判断是否应该触发（去重）
     */
    private boolean shouldFire(String ruleName) {
        Instant last = lastAlertTime.get(ruleName);
        if (last == null) {
            return true;
        }
        return System.currentTimeMillis() - last.toEpochMilli() > ALERT_DEDUP_WINDOW_MS;
    }

    /**
     * 获取告警历史（只读）
     */
    public List<Alert> getAlertHistory(int limit) {
        int size = Math.min(limit > 0 ? limit : 100, alertHistory.size());
        return new ArrayList<>(alertHistory.subList(0, size));
    }

    /**
     * 手动触发告警（用于外部事件）
     */
    public void triggerAlert(String ruleName, Severity severity, String message) {
        Alert alert = new Alert(ruleName, severity, message, Instant.now(), Collections.emptyMap());
        fireAlert(alert);
    }

    /**
     * 告警实体
     */
    public static class Alert {
        private final String ruleName;
        private final Severity severity;
        private final String message;
        private final Instant triggeredAt;
        private final Map<String, Object> context;

        public Alert(String ruleName, Severity severity, String message,
                     Instant triggeredAt, Map<String, Object> context) {
            this.ruleName = ruleName;
            this.severity = severity;
            this.message = message;
            this.triggeredAt = triggeredAt;
            this.context = context != null ? context : Collections.emptyMap();
        }

        public String getRuleName() { return ruleName; }
        public Severity getSeverity() { return severity; }
        public String getMessage() { return message; }
        public Instant getTriggeredAt() { return triggeredAt; }
        public Map<String, Object> getContext() { return context; }

        @Override
        public String toString() {
            return "Alert{rule=" + ruleName + ", severity=" + severity
                    + ", message=" + message + "}";
        }
    }

    /**
     * 告警监听器接口
     */
    public interface AlertListener {
        void onAlert(Alert alert);
    }
}
