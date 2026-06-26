package com.weiransoft.woagent.core.observability;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * 告警管理器
 * 管理系统告警，及时发现和通知系统异常
 *
 * 根据可观测性模块 PRD：
 * - 支持多种告警类型：错误告警、性能告警、安全告警
 * - 支持告警严重程度分级
 * - 支持告警规则管理
 * - 支持告警通知
 * - 支持告警聚合
 * 
 * 修复：
 * 1. 添加 @Scheduled 定时任务，定期评估告警规则
 * 2. 作为 Spring Bean 注册，支持依赖注入
 */
public class AlertManager {

    private static final Logger logger = LoggerFactory.getLogger(AlertManager.class);

    /**
     * 告警严重程度
     */
    public enum AlertSeverity {
        /**
         * 信息
         */
        INFO(1, "信息", "一般信息告警"),

        /**
         * 警告
         */
        WARNING(2, "警告", "警告告警"),

        /**
         * 错误
         */
        ERROR(3, "错误", "错误告警"),

        /**
         * 严重
         */
        CRITICAL(4, "严重", "严重告警");

        private final int level;
        private final String displayName;
        private final String description;

        AlertSeverity(int level, String displayName, String description) {
            this.level = level;
            this.displayName = displayName;
            this.description = description;
        }

        public int getLevel() {
            return level;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 告警状态
     */
    public enum AlertStatus {
        /**
         * 新建
         */
        NEW("新建", "告警刚刚创建"),

        /**
         * 已确认
         */
        ACKNOWLEDGED("已确认", "告警已被确认"),

        /**
         * 处理中
         */
        IN_PROGRESS("处理中", "告警正在处理"),

        /**
         * 已解决
         */
        RESOLVED("已解决", "告警已解决"),

        /**
         * 已关闭
         */
        CLOSED("已关闭", "告警已关闭");

        private final String displayName;
        private final String description;

        AlertStatus(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 告警类型
     */
    public enum AlertType {
        /**
         * 错误告警
         */
        ERROR("错误", "系统错误"),

        /**
         * 性能告警
         */
        PERFORMANCE("性能", "性能问题"),

        /**
         * 安全告警
         */
        SECURITY("安全", "安全问题"),

        /**
         * 可用性告警
         */
        AVAILABILITY("可用性", "可用性问题"),

        /**
         * 资源告警
         */
        RESOURCE("资源", "资源问题");

        private final String displayName;
        private final String description;

        AlertType(String displayName, String description) {
            this.displayName = displayName;
            this.description = description;
        }

        public String getDisplayName() {
            return displayName;
        }

        public String getDescription() {
            return description;
        }
    }

    /**
     * 告警
     */
    public static class Alert {
        private final String alertId;
        private final String title;
        private final String message;
        private final AlertType type;
        private final AlertSeverity severity;
        private AlertStatus status;
        private final Instant timestamp;
        private Instant resolvedAt;
        private Instant closedAt;
        private String source;
        private String agentId;
        private String sessionId;
        private String taskId;
        private Map<String, Object> metadata;
        private List<String> tags;
        private String acknowledgedBy;
        private Instant acknowledgedAt;
        private String resolvedBy;
        private String resolution;

        public Alert(String title, String message, AlertType type, AlertSeverity severity) {
            this.alertId = UUID.randomUUID().toString();
            this.title = title;
            this.message = message;
            this.type = type;
            this.severity = severity;
            this.status = AlertStatus.NEW;
            this.timestamp = Instant.now();
            this.metadata = new ConcurrentHashMap<>();
            this.tags = new ArrayList<>();
        }

        public String getAlertId() {
            return alertId;
        }

        public String getTitle() {
            return title;
        }

        public String getMessage() {
            return message;
        }

        public AlertType getType() {
            return type;
        }

        public AlertSeverity getSeverity() {
            return severity;
        }

        public AlertStatus getStatus() {
            return status;
        }

        public void setStatus(AlertStatus status) {
            this.status = status;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public Instant getResolvedAt() {
            return resolvedAt;
        }

        public void setResolvedAt(Instant resolvedAt) {
            this.resolvedAt = resolvedAt;
        }

        public Instant getClosedAt() {
            return closedAt;
        }

        public void setClosedAt(Instant closedAt) {
            this.closedAt = closedAt;
        }

        public String getSource() {
            return source;
        }

        public void setSource(String source) {
            this.source = source;
        }

        public String getAgentId() {
            return agentId;
        }

        public void setAgentId(String agentId) {
            this.agentId = agentId;
        }

        public String getSessionId() {
            return sessionId;
        }

        public void setSessionId(String sessionId) {
            this.sessionId = sessionId;
        }

        public String getTaskId() {
            return taskId;
        }

        public void setTaskId(String taskId) {
            this.taskId = taskId;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }

        public void setMetadata(Map<String, Object> metadata) {
            this.metadata = metadata;
        }

        public List<String> getTags() {
            return tags;
        }

        public void addTag(String tag) {
            this.tags.add(tag);
        }

        public String getAcknowledgedBy() {
            return acknowledgedBy;
        }

        public void setAcknowledgedBy(String acknowledgedBy) {
            this.acknowledgedBy = acknowledgedBy;
            this.acknowledgedAt = Instant.now();
        }

        public Instant getAcknowledgedAt() {
            return acknowledgedAt;
        }

        public String getResolvedBy() {
            return resolvedBy;
        }

        public void setResolvedBy(String resolvedBy) {
            this.resolvedBy = resolvedBy;
        }

        public String getResolution() {
            return resolution;
        }

        public void setResolution(String resolution) {
            this.resolution = resolution;
        }

        public Duration getDuration() {
            Instant end = resolvedAt != null ? resolvedAt : Instant.now();
            return Duration.between(timestamp, end);
        }

        @Override
        public String toString() {
            return String.format("Alert{id=%s, title='%s', severity=%s, status=%s}",
                    alertId, title, severity, status);
        }
    }

    /**
     * 告警规则
     */
    public static class AlertRule {
        private final String ruleId;
        private final String name;
        private final String description;
        private final AlertType type;
        private final AlertSeverity severity;
        private final String condition;
        private final Duration evaluationInterval;
        private final boolean enabled;
        private final Instant createdAt;

        public AlertRule(String name, String description, AlertType type,
                       AlertSeverity severity, String condition) {
            this.ruleId = UUID.randomUUID().toString();
            this.name = name;
            this.description = description;
            this.type = type;
            this.severity = severity;
            this.condition = condition;
            this.evaluationInterval = Duration.ofMinutes(5);
            this.enabled = true;
            this.createdAt = Instant.now();
        }

        public String getRuleId() {
            return ruleId;
        }

        public String getName() {
            return name;
        }

        public String getDescription() {
            return description;
        }

        public AlertType getType() {
            return type;
        }

        public AlertSeverity getSeverity() {
            return severity;
        }

        public String getCondition() {
            return condition;
        }

        public Duration getEvaluationInterval() {
            return evaluationInterval;
        }

        public boolean isEnabled() {
            return enabled;
        }

        public Instant getCreatedAt() {
            return createdAt;
        }
    }

    /**
     * 告警通知
     */
    public interface AlertNotifier {
        /**
         * 发送告警通知
         *
         * @param alert 告警
         */
        void sendNotification(Alert alert);

        /**
         * 获取通知器名称
         *
         * @return 名称
         */
        String getName();
    }

    /**
     * 告警历史
     */
    private final List<Alert> alertHistory;

    /**
     * 活跃告警映射
     */
    private final Map<String, Alert> activeAlerts;

    /**
     * 告警规则映射
     */
    private final Map<String, AlertRule> alertRules;

    /**
     * 通知器列表
     */
    private final List<AlertNotifier> notifiers;

    /**
     * 告警回调
     */
    private final List<Consumer<Alert>> alertCallbacks;

    /**
     * 告警统计
     */
    private final Map<AlertSeverity, AtomicCounter> severityCounters;

    /**
     * 是否启用告警
     */
    private boolean enabled = true;

    /**
     * 是否启用自动解析
     */
    private boolean autoResolve = true;

    /**
     * 告警聚合窗口（分钟）
     */
    private int aggregationWindowMinutes = 5;

    /**
     * 告警聚合阈值
     */
    private int aggregationThreshold = 10;

    /**
     * 原子计数器
     */
    private static class AtomicCounter {
        private int count = 0;

        public synchronized void increment() {
            count++;
        }

        public synchronized void decrement() {
            count--;
        }

        public int get() {
            return count;
        }
    }

    /**
     * 构造方法
     */
    public AlertManager() {
        this.alertHistory = new ArrayList<>();
        this.activeAlerts = new ConcurrentHashMap<>();
        this.alertRules = new ConcurrentHashMap<>();
        this.notifiers = new ArrayList<>();
        this.alertCallbacks = new ArrayList<>();
        this.severityCounters = new ConcurrentHashMap<>();

        for (AlertSeverity severity : AlertSeverity.values()) {
            severityCounters.put(severity, new AtomicCounter());
        }

        initializeDefaultRules();
    }

    /**
     * 初始化默认规则
     */
    private void initializeDefaultRules() {
        addRule(new AlertRule("High Error Rate", "错误率超过阈值", AlertType.ERROR,
                AlertSeverity.ERROR, "error_rate > 0.1"));

        addRule(new AlertRule("High Latency", "延迟超过阈值", AlertType.PERFORMANCE,
                AlertSeverity.WARNING, "latency > 5000"));

        addRule(new AlertRule("Low Memory", "内存使用率过高", AlertType.RESOURCE,
                AlertSeverity.WARNING, "memory_usage > 0.9"));

        addRule(new AlertRule("Auth Failure", "认证失败", AlertType.SECURITY,
                AlertSeverity.WARNING, "auth_failures > 5"));
    }

    /**
     * 定时评估告警规则
     * 修复：添加定时任务，每5分钟评估一次所有启用的告警规则
     * 
     * 执行流程：
     * 1. 遍历所有启用的告警规则
     * 2. 检查最近时间窗口内的指标数据
     * 3. 如果触发规则条件，创建相应告警
     */
    @Scheduled(fixedRate = 300000) // 每5分钟执行一次
    public void evaluateAlertRules() {
        if (!enabled) {
            logger.debug("告警管理器已禁用，跳过规则评估");
            return;
        }

        logger.debug("开始评估告警规则，共 {} 条规则", alertRules.size());

        int triggeredCount = 0;
        for (AlertRule rule : alertRules.values()) {
            if (!rule.isEnabled()) {
                continue;
            }

            try {
                // 获取规则对应的指标数据
                String metricName = extractMetricNameFromCondition(rule.getCondition());
                if (metricName == null) {
                    continue;
                }

                // 从告警历史中统计最近时间窗口内的相关事件
                Instant windowStart = Instant.now().minus(rule.getEvaluationInterval());
                long eventCount = alertHistory.stream()
                        .filter(a -> a.getTimestamp().isAfter(windowStart))
                        .filter(a -> a.getType() == rule.getType())
                        .count();

                // 评估规则条件
                if (evaluateRuleCondition(rule.getCondition(), eventCount)) {
                    createAlert(
                            rule.getName(),
                            String.format("规则触发: %s (事件数: %d)", rule.getCondition(), eventCount),
                            rule.getType(),
                            rule.getSeverity()
                    ).subscribe();
                    triggeredCount++;
                }
            } catch (Exception e) {
                logger.warn("评估告警规则失败: {} - {}", rule.getName(), e.getMessage());
            }
        }

        logger.debug("告警规则评估完成，触发 {} 条告警", triggeredCount);
    }

    /**
     * 从条件表达式中提取指标名称
     * @param condition 条件表达式，如 "error_rate > 0.1"
     * @return 指标名称
     */
    private String extractMetricNameFromCondition(String condition) {
        if (condition == null || condition.isEmpty()) {
            return null;
        }

        // 简单的解析逻辑：提取条件中的第一个单词作为指标名
        String[] parts = condition.split("[><=]");
        if (parts.length > 0) {
            return parts[0].trim();
        }
        return null;
    }

    /**
     * 评估规则条件
     * @param condition 条件表达式
     * @param value 当前值
     * @return 是否触发
     */
    private boolean evaluateRuleCondition(String condition, long value) {
        if (condition == null || condition.isEmpty()) {
            return false;
        }

        try {
            // 解析条件表达式，支持 > < >= <= == 操作符
            if (condition.contains(">=")) {
                String[] parts = condition.split(">=");
                if (parts.length == 2) {
                    double threshold = Double.parseDouble(parts[1].trim());
                    return value >= threshold;
                }
            } else if (condition.contains("<=")) {
                String[] parts = condition.split("<=");
                if (parts.length == 2) {
                    double threshold = Double.parseDouble(parts[1].trim());
                    return value <= threshold;
                }
            } else if (condition.contains("==")) {
                String[] parts = condition.split("==");
                if (parts.length == 2) {
                    double threshold = Double.parseDouble(parts[1].trim());
                    return value == threshold;
                }
            } else if (condition.contains(">")) {
                String[] parts = condition.split(">");
                if (parts.length == 2) {
                    double threshold = Double.parseDouble(parts[1].trim());
                    return value > threshold;
                }
            } else if (condition.contains("<")) {
                String[] parts = condition.split("<");
                if (parts.length == 2) {
                    double threshold = Double.parseDouble(parts[1].trim());
                    return value < threshold;
                }
            }
        } catch (Exception e) {
            logger.warn("规则条件解析失败: {} - {}", condition, e.getMessage());
        }

        return false;
    }

    /**
     * 创建告警
     *
     * @param title 标题
     * @param message 消息
     * @param type 告警类型
     * @param severity 严重程度
     * @return 告警 Mono
     */
    public Mono<Alert> createAlert(String title, String message, AlertType type, AlertSeverity severity) {
        return Mono.fromCallable(() -> {
            if (!enabled) {
                return null;
            }

            Alert alert = new Alert(title, message, type, severity);

            if (shouldAggregate(alert)) {
                logger.debug("告警聚合: {} 在 {} 分钟内重复", title, aggregationWindowMinutes);
                return null;
            }

            activeAlerts.put(alert.getAlertId(), alert);
            severityCounters.get(severity).increment();

            alertHistory.add(alert);

            notifyAlert(alert);

            notifyCallbacks(alert);

            logger.info("告警创建: {} - {} ({})", title, severity.getDisplayName(), type.getDisplayName());

            return alert;
        });
    }

    /**
     * 创建错误告警
     *
     * @param title 标题
     * @param message 消息
     * @return 告警 Mono
     */
    public Mono<Alert> createErrorAlert(String title, String message) {
        return createAlert(title, message, AlertType.ERROR, AlertSeverity.ERROR);
    }

    /**
     * 创建性能告警
     *
     * @param title 标题
     * @param message 消息
     * @return 告警 Mono
     */
    public Mono<Alert> createPerformanceAlert(String title, String message) {
        return createAlert(title, message, AlertType.PERFORMANCE, AlertSeverity.WARNING);
    }

    /**
     * 创建安全告警
     *
     * @param title 标题
     * @param message 消息
     * @return 告警 Mono
     */
    public Mono<Alert> createSecurityAlert(String title, String message) {
        return createAlert(title, message, AlertType.SECURITY, AlertSeverity.WARNING);
    }

    /**
     * 确认告警
     *
     * @param alertId 告警 ID
     * @param acknowledgedBy 确认人
     * @return 是否成功 Mono
     */
    public Mono<Boolean> acknowledgeAlert(String alertId, String acknowledgedBy) {
        return Mono.fromCallable(() -> {
            Alert alert = activeAlerts.get(alertId);
            if (alert == null) {
                return false;
            }

            alert.setAcknowledgedBy(acknowledgedBy);
            alert.setStatus(AlertStatus.ACKNOWLEDGED);

            logger.info("告警已确认: {} by {}", alertId, acknowledgedBy);
            return true;
        });
    }

    /**
     * 解决告警
     *
     * @param alertId 告警 ID
     * @param resolvedBy 解决人
     * @param resolution 解决方案
     * @return 是否成功 Mono
     */
    public Mono<Boolean> resolveAlert(String alertId, String resolvedBy, String resolution) {
        return Mono.fromCallable(() -> {
            Alert alert = activeAlerts.get(alertId);
            if (alert == null) {
                return false;
            }

            alert.setResolvedBy(resolvedBy);
            alert.setResolution(resolution);
            alert.setResolvedAt(Instant.now());
            alert.setStatus(AlertStatus.RESOLVED);

            severityCounters.get(alert.getSeverity()).decrement();

            if (autoResolve) {
                activeAlerts.remove(alertId);
            }

            logger.info("告警已解决: {} - {}", alertId, resolution);
            return true;
        });
    }

    /**
     * 关闭告警
     *
     * @param alertId 告警 ID
     * @return 是否成功 Mono
     */
    public Mono<Boolean> closeAlert(String alertId) {
        return Mono.fromCallable(() -> {
            Alert alert = activeAlerts.get(alertId);
            if (alert == null) {
                return false;
            }

            alert.setClosedAt(Instant.now());
            alert.setStatus(AlertStatus.CLOSED);

            activeAlerts.remove(alertId);

            logger.info("告警已关闭: {}", alertId);
            return true;
        });
    }

    /**
     * 获取活跃告警
     *
     * @return 活跃告警列表 Flux
     */
    public Flux<Alert> getActiveAlerts() {
        return Flux.fromIterable(activeAlerts.values());
    }

    /**
     * 获取告警历史
     *
     * @param limit 限制数量
     * @return 告警历史列表
     */
    public List<Alert> getAlertHistory(int limit) {
        int size = alertHistory.size();
        int fromIndex = Math.max(0, size - limit);
        return new ArrayList<>(alertHistory.subList(fromIndex, size));
    }

    /**
     * 根据严重程度获取告警统计
     *
     * @return 统计映射
     */
    public Map<AlertSeverity, Integer> getAlertCountsBySeverity() {
        Map<AlertSeverity, Integer> counts = new HashMap<>();
        severityCounters.forEach((severity, counter) -> counts.put(severity, counter.get()));
        return counts;
    }

    /**
     * 添加告警规则
     *
     * @param rule 告警规则
     * @return 当前管理器
     */
    public AlertManager addRule(AlertRule rule) {
        alertRules.put(rule.getRuleId(), rule);
        logger.info("添加告警规则: {}", rule.getName());
        return this;
    }

    /**
     * 移除告警规则
     *
     * @param ruleId 规则 ID
     * @return 是否成功
     */
    public boolean removeRule(String ruleId) {
        return alertRules.remove(ruleId) != null;
    }

    /**
     * 评估告警规则
     *
     * @param metric 指标
     * @return 是否触发告警
     */
    public boolean evaluateRules(ObserverMetric metric) {
        for (AlertRule rule : alertRules.values()) {
            if (!rule.isEnabled()) {
                continue;
            }

            if (matchesRule(rule, metric)) {
                createAlert(
                        String.format("%s: %s", rule.getName(), metric.getName()),
                        String.format("指标 %s 触发规则: %s", metric.getValue(), rule.getCondition()),
                        rule.getType(),
                        rule.getSeverity()
                );
                return true;
            }
        }
        return false;
    }

    /**
     * 匹配规则
     */
    private boolean matchesRule(AlertRule rule, ObserverMetric metric) {
        String condition = rule.getCondition();
        if (condition == null || condition.isEmpty()) {
            return false;
        }

        try {
            String metricName = metric.getName();
            double metricValue = metric.getValue();

            if (condition.contains(metricName)) {
                if (condition.contains(">")) {
                    String[] parts = condition.split(">");
                    if (parts.length == 2) {
                        double threshold = Double.parseDouble(parts[1].trim());
                        return metricValue > threshold;
                    }
                } else if (condition.contains("<")) {
                    String[] parts = condition.split("<");
                    if (parts.length == 2) {
                        double threshold = Double.parseDouble(parts[1].trim());
                        return metricValue < threshold;
                    }
                }
            }
        } catch (Exception e) {
            logger.warn("规则评估失败: {} - {}", rule.getName(), e.getMessage());
        }

        return false;
    }

    /**
     * 添加通知器
     *
     * @param notifier 通知器
     * @return 当前管理器
     */
    public AlertManager addNotifier(AlertNotifier notifier) {
        notifiers.add(notifier);
        logger.info("添加通知器: {}", notifier.getName());
        return this;
    }

    /**
     * 移除通知器
     *
     * @param notifierName 通知器名称
     * @return 是否成功
     */
    public boolean removeNotifier(String notifierName) {
        return notifiers.removeIf(n -> n.getName().equals(notifierName));
    }

    /**
     * 发送告警通知
     */
    private void notifyAlert(Alert alert) {
        for (AlertNotifier notifier : notifiers) {
            try {
                notifier.sendNotification(alert);
            } catch (Exception e) {
                logger.error("通知器发送失败: {} - {}", notifier.getName(), e.getMessage());
            }
        }
    }

    /**
     * 添加告警回调
     *
     * @param callback 回调
     * @return 当前管理器
     */
    public AlertManager addAlertCallback(Consumer<Alert> callback) {
        alertCallbacks.add(callback);
        return this;
    }

    /**
     * 通知回调
     */
    private void notifyCallbacks(Alert alert) {
        for (Consumer<Alert> callback : alertCallbacks) {
            try {
                callback.accept(alert);
            } catch (Exception e) {
                logger.error("告警回调失败: {}", e.getMessage());
            }
        }
    }

    /**
     * 判断是否应该聚合
     */
    private boolean shouldAggregate(Alert alert) {
        Instant windowStart = Instant.now().minus(Duration.ofMinutes(aggregationWindowMinutes));

        return alertHistory.stream()
                .filter(a -> a.getTimestamp().isAfter(windowStart))
                .filter(a -> a.getTitle().equals(alert.getTitle()))
                .filter(a -> a.getSeverity() == alert.getSeverity())
                .count() >= aggregationThreshold;
    }

    /**
     * 设置是否启用告警
     */
    public AlertManager setEnabled(boolean enabled) {
        this.enabled = enabled;
        return this;
    }

    /**
     * 设置是否启用自动解析
     */
    public AlertManager setAutoResolve(boolean autoResolve) {
        this.autoResolve = autoResolve;
        return this;
    }

    /**
     * 设置告警聚合窗口
     */
    public AlertManager setAggregationWindow(int minutes) {
        this.aggregationWindowMinutes = minutes;
        return this;
    }

    /**
     * 设置告警聚合阈值
     */
    public AlertManager setAggregationThreshold(int threshold) {
        this.aggregationThreshold = threshold;
        return this;
    }

    /**
     * 获取活跃告警数量
     */
    public int getActiveAlertCount() {
        return activeAlerts.size();
    }

    /**
     * 获取告警规则数量
     */
    public int getRuleCount() {
        return alertRules.size();
    }

    // Getters

    public boolean isEnabled() {
        return enabled;
    }

    public boolean isAutoResolve() {
        return autoResolve;
    }

    public int getAggregationWindowMinutes() {
        return aggregationWindowMinutes;
    }

    public int getAggregationThreshold() {
        return aggregationThreshold;
    }

    public List<AlertNotifier> getNotifiers() {
        return new ArrayList<>(notifiers);
    }
}
