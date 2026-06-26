package com.weiransoft.woagent.business.swarm.monitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;

/**
 * 性能监控器
 * 收集和报告系统性能指标
 * 
 * 根据智能代理集群模块 PRD，PerformanceMonitor 负责：
 * - 收集性能指标
 * - 生成性能报告
 * - 告警管理
 * - 历史数据追踪
 */
@Component
public class PerformanceMonitor {

    private static final Logger logger = LoggerFactory.getLogger(PerformanceMonitor.class);

    /**
     * 指标存储
     */
    private final Map<String, Metric> metrics;

    /**
     * 指标历史
     */
    private final Map<String, List<MetricPoint>> metricHistory;

    /**
     * 告警规则
     */
    private final Map<String, AlertRule> alertRules;

    /**
     * 活跃告警
     */
    private final List<Alert> activeAlerts;

    /**
     * 告警历史
     */
    private final List<Alert> alertHistory;

    /**
     * 事件监听器
     */
    private final List<MetricListener> listeners;

    /**
     * 历史数据保留时间（毫秒）
     */
    private long historyRetentionMs = Duration.ofHours(24).toMillis();

    /**
     * 构造方法
     */
    public PerformanceMonitor() {
        this.metrics = new ConcurrentHashMap<>();
        this.metricHistory = new ConcurrentHashMap<>();
        this.alertRules = new ConcurrentHashMap<>();
        this.activeAlerts = new CopyOnWriteArrayList<>();
        this.alertHistory = new CopyOnWriteArrayList<>();
        this.listeners = new CopyOnWriteArrayList<>();

        // 初始化默认指标
        initializeDefaultMetrics();
    }

    /**
     * 初始化默认指标
     */
    private void initializeDefaultMetrics() {
        // 任务相关指标
        registerMetric("tasks.total", MetricType.COUNTER, "总任务数");
        registerMetric("tasks.completed", MetricType.COUNTER, "完成任务数");
        registerMetric("tasks.failed", MetricType.COUNTER, "失败任务数");
        registerMetric("tasks.active", MetricType.GAUGE, "活跃任务数");

        // 执行时间指标
        registerMetric("execution.time.avg", MetricType.GAUGE, "平均执行时间(ms)");
        registerMetric("execution.time.max", MetricType.GAUGE, "最大执行时间(ms)");
        registerMetric("execution.time.min", MetricType.GAUGE, "最小执行时间(ms)");

        // 队列指标
        registerMetric("queue.size", MetricType.GAUGE, "队列大小");
        registerMetric("queue.wait_time", MetricType.GAUGE, "队列等待时间(ms)");

        // LLM 指标
        registerMetric("llm.requests", MetricType.COUNTER, "LLM 请求数");
        registerMetric("llm.tokens", MetricType.COUNTER, "Token 使用量");
        registerMetric("llm.latency", MetricType.GAUGE, "LLM 延迟(ms)");

        // 资源指标
        registerMetric("memory.used", MetricType.GAUGE, "内存使用(MB)");
        registerMetric("cpu.usage", MetricType.GAUGE, "CPU 使用率(%)");

        // 初始化默认告警规则
        registerAlertRule("high_failure_rate", "tasks.failed", 
                AlertCondition.GREATER_THAN, 10, Duration.ofMinutes(5));
        registerAlertRule("high_latency", "execution.time.avg",
                AlertCondition.GREATER_THAN, 30000, Duration.ofMinutes(5));
        registerAlertRule("queue_backlog", "queue.size",
                AlertCondition.GREATER_THAN, 100, Duration.ofMinutes(5));

        // === 新增告警规则 (2026-06-10) - 修复 P1 告警规则完善 ===

        // 1. LLM 相关告警
        registerAlertRule("llm_high_latency", "llm.latency",
                AlertCondition.GREATER_THAN, 10000, Duration.ofMinutes(3));
        registerAlertRule("llm_token_overrun", "llm.tokens",
                AlertCondition.GREATER_THAN, 1000000, Duration.ofHours(1));

        // 2. 资源告警
        registerAlertRule("memory_high", "memory.used",
                AlertCondition.GREATER_THAN, 4096, Duration.ofMinutes(5));
        registerAlertRule("cpu_high", "cpu.usage",
                AlertCondition.GREATER_THAN, 85, Duration.ofMinutes(2));

        // 3. 任务指标告警
        registerAlertRule("active_task_overload", "tasks.active",
                AlertCondition.GREATER_THAN, 200, Duration.ofMinutes(2));
        registerAlertRule("task_success_rate_low", "tasks.completed",
                AlertCondition.LESS_THAN, 50, Duration.ofMinutes(10));

        // 4. 队列告警
        registerAlertRule("queue_wait_too_long", "queue.wait_time",
                AlertCondition.GREATER_THAN, 60000, Duration.ofMinutes(3));

        // 5. 执行时间告警
        registerAlertRule("execution_max_too_long", "execution.time.max",
                AlertCondition.GREATER_THAN, 120000, Duration.ofMinutes(3));
        registerAlertRule("execution_min_suspicious", "execution.time.min",
                AlertCondition.LESS_THAN, 0, Duration.ofMinutes(5));
    }

    /**
     * 注册指标
     * 
     * @param name 指标名称
     * @param type 指标类型
     * @param description 描述
     */
    public void registerMetric(String name, MetricType type, String description) {
        metrics.put(name, new Metric(name, type, description));
        metricHistory.put(name, new CopyOnWriteArrayList<>());
        logger.debug("注册指标: {} ({})", name, type);
    }

    /**
     * 记录指标值
     * 
     * @param name 指标名称
     * @param value 值
     * @return 是否成功 Mono
     */
    public Mono<Boolean> record(String name, double value) {
        return Mono.fromCallable(() -> {
            Metric metric = metrics.get(name);
            if (metric == null) {
                logger.warn("未知指标: {}", name);
                return false;
            }

            // 更新指标值
            metric.record(value);

            // 记录历史
            MetricPoint point = new MetricPoint(name, value, Instant.now());
            metricHistory.get(name).add(point);

            // 清理过期历史
            cleanupHistory(name);

            // 检查告警
            checkAlerts(name, value);

            // 通知监听器
            notifyListeners(name, value);

            return true;
        });
    }

    /**
     * 增加计数器
     * 
     * @param name 指标名称
     * @param delta 增量
     * @return 是否成功 Mono
     */
    public Mono<Boolean> increment(String name, double delta) {
        return Mono.fromCallable(() -> {
            Metric metric = metrics.get(name);
            if (metric == null || metric.getType() != MetricType.COUNTER) {
                return false;
            }

            metric.increment(delta);
            return true;
        });
    }

    /**
     * 增加计数器（增量为 1）
     * 
     * @param name 指标名称
     * @return 是否成功 Mono
     */
    public Mono<Boolean> increment(String name) {
        return increment(name, 1);
    }

    /**
     * 获取指标值
     * 
     * @param name 指标名称
     * @return 指标值 Mono
     */
    public Mono<Double> getValue(String name) {
        return Mono.fromCallable(() -> {
            Metric metric = metrics.get(name);
            return metric != null ? metric.getValue() : null;
        });
    }

    /**
     * 获取指标历史
     * 
     * @param name 指标名称
     * @param duration 时间范围
     * @return 指标历史 Mono
     */
    public Mono<List<MetricPoint>> getHistory(String name, Duration duration) {
        return Mono.fromCallable(() -> {
            List<MetricPoint> history = metricHistory.get(name);
            if (history == null) {
                return Collections.emptyList();
            }

            Instant threshold = Instant.now().minus(duration);
            List<MetricPoint> result = new ArrayList<>();
            for (MetricPoint point : history) {
                if (point.getTimestamp().isAfter(threshold)) {
                    result.add(point);
                }
            }
            return result;
        });
    }

    /**
     * 获取所有指标
     * 
     * @return 指标列表 Mono
     */
    public Mono<List<Metric>> getAllMetrics() {
        return Mono.just(new ArrayList<>(metrics.values()));
    }

    /**
     * 注册告警规则
     * 
     * @param ruleId 规则 ID
     * @param metricName 指标名称
     * @param condition 条件
     * @param threshold 阈值
     * @param duration 持续时间
     */
    public void registerAlertRule(String ruleId, String metricName, 
                                   AlertCondition condition, double threshold,
                                   Duration duration) {
        AlertRule rule = new AlertRule(ruleId, metricName, condition, threshold, duration);
        alertRules.put(ruleId, rule);
        logger.info("注册告警规则: {} (指标: {}, 条件: {} {})", 
                ruleId, metricName, condition, threshold);
    }

    /**
     * 检查告警
     */
    private void checkAlerts(String metricName, double value) {
        for (AlertRule rule : alertRules.values()) {
            if (!rule.getMetricName().equals(metricName)) {
                continue;
            }

            boolean triggered = false;
            switch (rule.getCondition()) {
                case GREATER_THAN:
                    triggered = value > rule.getThreshold();
                    break;
                case LESS_THAN:
                    triggered = value < rule.getThreshold();
                    break;
                case EQUALS:
                    triggered = Math.abs(value - rule.getThreshold()) < 0.001;
                    break;
                case NOT_EQUALS:
                    triggered = Math.abs(value - rule.getThreshold()) >= 0.001;
                    break;
            }

            if (triggered) {
                triggerAlert(rule, value);
            }
        }
    }

    /**
     * 触发告警
     */
    private void triggerAlert(AlertRule rule, double value) {
        // 检查是否已存在相同告警
        boolean exists = activeAlerts.stream()
                .anyMatch(a -> a.getRuleId().equals(rule.getRuleId()));

        if (!exists) {
            Alert alert = new Alert(
                    UUID.randomUUID().toString(),
                    rule.getRuleId(),
                    rule.getMetricName(),
                    value,
                    rule.getThreshold(),
                    Instant.now()
            );
            activeAlerts.add(alert);
            alertHistory.add(alert);

            logger.warn("告警触发: {} (指标: {}, 值: {}, 阈值: {})", 
                    rule.getRuleId(), rule.getMetricName(), value, rule.getThreshold());
        }
    }

    /**
     * 清除告警
     * 
     * @param alertId 告警 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> clearAlert(String alertId) {
        return Mono.fromCallable(() -> {
            Iterator<Alert> iterator = activeAlerts.iterator();
            while (iterator.hasNext()) {
                Alert alert = iterator.next();
                if (alert.getAlertId().equals(alertId)) {
                    alert.setClearedAt(Instant.now());
                    iterator.remove();
                    logger.info("清除告警: {}", alertId);
                    return true;
                }
            }
            return false;
        });
    }

    /**
     * 获取活跃告警
     * 
     * @return 活跃告警列表 Mono
     */
    public Mono<List<Alert>> getActiveAlerts() {
        return Mono.just(new ArrayList<>(activeAlerts));
    }

    /**
     * 获取告警历史
     * 
     * @param duration 时间范围
     * @return 告警历史 Mono
     */
    public Mono<List<Alert>> getAlertHistory(Duration duration) {
        return Mono.fromCallable(() -> {
            Instant threshold = Instant.now().minus(duration);
            List<Alert> result = new ArrayList<>();
            for (Alert alert : alertHistory) {
                if (alert.getTriggeredAt().isAfter(threshold)) {
                    result.add(alert);
                }
            }
            return result;
        });
    }

    /**
     * 添加监听器
     * 
     * @param listener 监听器
     */
    public void addListener(MetricListener listener) {
        listeners.add(listener);
    }

    /**
     * 通知监听器
     */
    private void notifyListeners(String name, double value) {
        for (MetricListener listener : listeners) {
            try {
                listener.onMetricRecorded(name, value);
            } catch (Exception e) {
                logger.error("监听器异常: {}", e.getMessage());
            }
        }
    }

    /**
     * 清理过期历史
     */
    private void cleanupHistory(String name) {
        List<MetricPoint> history = metricHistory.get(name);
        if (history == null) {
            return;
        }

        Instant threshold = Instant.now().minusMillis(historyRetentionMs);
        history.removeIf(p -> p.getTimestamp().isBefore(threshold));
    }

    /**
     * 生成性能报告
     * 
     * @return 性能报告 Mono
     */
    public Mono<PerformanceReport> generateReport() {
        return Mono.fromCallable(() -> {
            PerformanceReport report = new PerformanceReport();
            report.setGeneratedAt(Instant.now());

            // 收集指标快照
            Map<String, Double> metricValues = new HashMap<>();
            for (Map.Entry<String, Metric> entry : metrics.entrySet()) {
                metricValues.put(entry.getKey(), entry.getValue().getValue());
            }
            report.setMetrics(metricValues);

            // 收集告警信息
            report.setActiveAlerts(new ArrayList<>(activeAlerts));

            return report;
        });
    }

    // ==================== 内部类 ====================

    /**
     * 指标类型枚举
     */
    public enum MetricType {
        COUNTER("计数器", "累计值"),
        GAUGE("仪表", "瞬时值"),
        HISTOGRAM("直方图", "分布值");

        private final String displayName;
        private final String description;

        MetricType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() { return displayName; }
        public String getDescription() { return description; }
    }

    /**
     * 告警条件枚举
     */
    public enum AlertCondition {
        GREATER_THAN("大于"),
        LESS_THAN("小于"),
        EQUALS("等于"),
        NOT_EQUALS("不等于");

        private final String displayName;

        AlertCondition(String displayName) {
            this.displayName = displayName;
        }

        public String getDisplayName() { return displayName; }
    }

    /**
     * 指标监听器接口
     */
    public interface MetricListener {
        void onMetricRecorded(String name, double value);
    }
}
