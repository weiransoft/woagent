package com.weiransoft.woagent.core.security.threat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Serializable;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

/**
 * 威胁检测器
 * 检测恶意行为和异常活动
 *
 * 根据安全模块 PRD：
 * - 支持多种威胁类型检测
 * - 支持异常行为分析
 * - 支持实时威胁监控
 * - 支持威胁评分
 * - 支持威胁情报集成
 */
public class ThreatDetector {

    private static final Logger logger = LoggerFactory.getLogger(ThreatDetector.class);

    /**
     * 威胁级别
     */
    public enum ThreatLevel {
        /**
         * 低风险
         */
        LOW(1, "低", "低风险威胁"),

        /**
         * 中风险
         */
        MEDIUM(2, "中", "中风险威胁"),

        /**
         * 高风险
         */
        HIGH(3, "高", "高风险威胁"),

        /**
         * 严重
         */
        CRITICAL(4, "严重", "严重威胁");

        private final int level;
        private final String displayName;
        private final String description;

        ThreatLevel(int level, String displayName, String description) {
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
     * 威胁类型
     */
    public enum ThreatType {
        /**
         * 暴力破解
         */
        BRUTE_FORCE("暴力破解", "暴力破解尝试"),

        /**
         * SQL 注入
         */
        SQL_INJECTION("SQL注入", "SQL注入攻击"),

        /**
         * XSS 攻击
         */
        XSS("XSS攻击", "跨站脚本攻击"),

        /**
         * 权限提升
         */
        PRIVILEGE_ESCALATION("权限提升", "权限提升尝试"),

        /**
         * 拒绝服务
         */
        DOS("拒绝服务", "DoS攻击"),

        /**
         * 数据泄露
         */
        DATA_LEAK("数据泄露", "敏感数据泄露"),

        /**
         * 异常行为
         */
        ANOMALY("异常行为", "异常行为检测"),

        /**
         * 可疑活动
         */
        SUSPICIOUS_ACTIVITY("可疑活动", "可疑活动检测");

        private final String displayName;
        private final String description;

        ThreatType(String displayName, String description) {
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
     * 威胁情报
     */
    public static class ThreatIntelligence implements Serializable {
        private final String intelligenceId;
        private final ThreatType type;
        private final String indicator;
        private final ThreatLevel severity;
        private final String description;
        private final Instant timestamp;
        private final Map<String, Object> metadata;

        public ThreatIntelligence(ThreatType type, String indicator, ThreatLevel severity, String description) {
            this.intelligenceId = UUID.randomUUID().toString();
            this.type = type;
            this.indicator = indicator;
            this.severity = severity;
            this.description = description;
            this.timestamp = Instant.now();
            this.metadata = new ConcurrentHashMap<>();
        }

        public String getIntelligenceId() {
            return intelligenceId;
        }

        public ThreatType getType() {
            return type;
        }

        public String getIndicator() {
            return indicator;
        }

        public ThreatLevel getSeverity() {
            return severity;
        }

        public String getDescription() {
            return description;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public Map<String, Object> getMetadata() {
            return metadata;
        }
    }

    /**
     * 威胁报告
     */
    public static class ThreatReport implements Serializable {
        private final String reportId;
        private final String source;
        private final ThreatType type;
        private final ThreatLevel level;
        private final String description;
        private final double score;
        private final Instant timestamp;
        private final Map<String, Object> evidence;
        private final List<String> recommendedActions;
        private final boolean confirmed;

        public ThreatReport(String source, ThreatType type, ThreatLevel level,
                          String description, double score) {
            this.reportId = UUID.randomUUID().toString();
            this.source = source;
            this.type = type;
            this.level = level;
            this.description = description;
            this.score = score;
            this.timestamp = Instant.now();
            this.evidence = new ConcurrentHashMap<>();
            this.recommendedActions = new ArrayList<>();
            this.confirmed = false;
        }

        public String getReportId() {
            return reportId;
        }

        public String getSource() {
            return source;
        }

        public ThreatType getType() {
            return type;
        }

        public ThreatLevel getLevel() {
            return level;
        }

        public String getDescription() {
            return description;
        }

        public double getScore() {
            return score;
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public Map<String, Object> getEvidence() {
            return evidence;
        }

        public void addEvidence(String key, Object value) {
            evidence.put(key, value);
        }

        public List<String> getRecommendedActions() {
            return recommendedActions;
        }

        public void addRecommendedAction(String action) {
            recommendedActions.add(action);
        }

        public boolean isConfirmed() {
            return confirmed;
        }

        public ThreatReport confirmed() {
            return this;
        }
    }

    /**
     * 活动日志
     */
    public static class ActivityLog implements Serializable {
        private final String logId;
        private final String source;
        private final String action;
        private final String target;
        private final Map<String, Object> details;
        private final Instant timestamp;
        private final String ipAddress;
        private final String userId;

        public ActivityLog(String source, String action, String target) {
            this.logId = UUID.randomUUID().toString();
            this.source = source;
            this.action = action;
            this.target = target;
            this.details = new ConcurrentHashMap<>();
            this.timestamp = Instant.now();
            this.ipAddress = null;
            this.userId = null;
        }

        public String getLogId() {
            return logId;
        }

        public String getSource() {
            return source;
        }

        public String getAction() {
            return action;
        }

        public String getTarget() {
            return target;
        }

        public Map<String, Object> getDetails() {
            return details;
        }

        public void addDetail(String key, Object value) {
            details.put(key, value);
        }

        public Instant getTimestamp() {
            return timestamp;
        }

        public String getIpAddress() {
            return ipAddress;
        }

        public void setIpAddress(String ipAddress) {
        }

        public String getUserId() {
            return userId;
        }

        public void setUserId(String userId) {
        }
    }

    /**
     * 威胁检测规则
     */
    public static class DetectionRule {
        private final String ruleId;
        private final String name;
        private final ThreatType threatType;
        private final ThreatLevel severity;
        private final String condition;
        private final double threshold;
        private final boolean enabled;

        public DetectionRule(String name, ThreatType threatType, ThreatLevel severity,
                          String condition, double threshold) {
            this.ruleId = UUID.randomUUID().toString();
            this.name = name;
            this.threatType = threatType;
            this.severity = severity;
            this.condition = condition;
            this.threshold = threshold;
            this.enabled = true;
        }

        public String getRuleId() {
            return ruleId;
        }

        public String getName() {
            return name;
        }

        public ThreatType getThreatType() {
            return threatType;
        }

        public ThreatLevel getSeverity() {
            return severity;
        }

        public String getCondition() {
            return condition;
        }

        public double getThreshold() {
            return threshold;
        }

        public boolean isEnabled() {
            return enabled;
        }
    }

    /**
     * 检测器配置
     */
    public static class DetectorConfig {
        /**
         * 是否启用检测
         */
        private boolean enabled = true;

        /**
         * 最小威胁分数
         */
        private double minThreatScore = 0.5;

        /**
         * 滑动窗口大小（分钟）
         */
        private int windowSizeMinutes = 5;

        /**
         * 速率限制阈值
         */
        private int rateLimitThreshold = 10;

        /**
         * 是否启用机器学习检测
         */
        private boolean enableMlDetection = false;

        /**
         * 是否启用威胁情报
         */
        private boolean enableThreatIntelligence = true;

        public boolean isEnabled() {
            return enabled;
        }

        public DetectorConfig setEnabled(boolean enabled) {
            this.enabled = enabled;
            return this;
        }

        public double getMinThreatScore() {
            return minThreatScore;
        }

        public DetectorConfig setMinThreatScore(double minThreatScore) {
            this.minThreatScore = minThreatScore;
            return this;
        }

        public int getWindowSizeMinutes() {
            return windowSizeMinutes;
        }

        public DetectorConfig setWindowSizeMinutes(int windowSizeMinutes) {
            this.windowSizeMinutes = windowSizeMinutes;
            return this;
        }

        public int getRateLimitThreshold() {
            return rateLimitThreshold;
        }

        public DetectorConfig setRateLimitThreshold(int rateLimitThreshold) {
            this.rateLimitThreshold = rateLimitThreshold;
            return this;
        }

        public boolean isEnableMlDetection() {
            return enableMlDetection;
        }

        public DetectorConfig setEnableMlDetection(boolean enableMlDetection) {
            this.enableMlDetection = enableMlDetection;
            return this;
        }

        public boolean isEnableThreatIntelligence() {
            return enableThreatIntelligence;
        }

        public DetectorConfig setEnableThreatIntelligence(boolean enableThreatIntelligence) {
            this.enableThreatIntelligence = enableThreatIntelligence;
            return this;
        }
    }

    /**
     * 检测规则映射
     */
    private final Map<String, DetectionRule> detectionRules;

    /**
     * 威胁情报库
     */
    private final Map<String, ThreatIntelligence> threatIntelligence;

    /**
     * 活动日志缓存
     */
    private final List<ActivityLog> activityLogs;

    /**
     * 威胁报告历史
     */
    private final List<ThreatReport> threatReports;

    /**
     * 统计信息
     */
    private final Map<ThreatType, AtomicCounter> threatCounters;

    /**
     * 速率限制计数器
     */
    private final Map<String, RateLimiter> rateLimiters;

    /**
     * 检测器配置
     */
    private DetectorConfig config;

    /**
     * 原子计数器
     */
    private static class AtomicCounter {
        private int count = 0;

        public synchronized void increment() {
            count++;
        }

        public synchronized int get() {
            return count;
        }
    }

    /**
     * 速率限制器
     */
    private static class RateLimiter {
        private final int maxRequests;
        private final long windowMs;
        private final List<Long> timestamps;

        public RateLimiter(int maxRequests, long windowMs) {
            this.maxRequests = maxRequests;
            this.windowMs = windowMs;
            this.timestamps = new ArrayList<>();
        }

        public synchronized boolean isAllowed() {
            long now = System.currentTimeMillis();
            timestamps.removeIf(t -> now - t > windowMs);

            if (timestamps.size() < maxRequests) {
                timestamps.add(now);
                return true;
            }
            return false;
        }

        public synchronized int getCurrentCount() {
            long now = System.currentTimeMillis();
            timestamps.removeIf(t -> now - t > windowMs);
            return timestamps.size();
        }
    }

    /**
     * 构造方法
     */
    public ThreatDetector() {
        this.detectionRules = new ConcurrentHashMap<>();
        this.threatIntelligence = new ConcurrentHashMap<>();
        this.activityLogs = new ArrayList<>();
        this.threatReports = new ArrayList<>();
        this.threatCounters = new ConcurrentHashMap<>();
        this.rateLimiters = new ConcurrentHashMap<>();
        this.config = new DetectorConfig();

        for (ThreatType type : ThreatType.values()) {
            threatCounters.put(type, new AtomicCounter());
        }

        initializeDefaultRules();
    }

    /**
     * 初始化默认规则
     */
    private void initializeDefaultRules() {
        addRule(new DetectionRule("暴力破解检测", ThreatType.BRUTE_FORCE, ThreatLevel.HIGH,
                "failed_login_count > 5", 0.8));

        addRule(new DetectionRule("SQL注入检测", ThreatType.SQL_INJECTION, ThreatLevel.CRITICAL,
                "contains_sql_injection", 0.9));

        addRule(new DetectionRule("XSS攻击检测", ThreatType.XSS, ThreatLevel.HIGH,
                "contains_xss_pattern", 0.85));

        addRule(new DetectionRule("异常行为检测", ThreatType.ANOMALY, ThreatLevel.MEDIUM,
                "unusual_access_pattern", 0.6));

        addRule(new DetectionRule("可疑活动检测", ThreatType.SUSPICIOUS_ACTIVITY, ThreatLevel.MEDIUM,
                "suspicious_behavior", 0.5));
    }

    /**
     * 添加检测规则
     *
     * @param rule 检测规则
     * @return 当前检测器
     */
    public ThreatDetector addRule(DetectionRule rule) {
        detectionRules.put(rule.getRuleId(), rule);
        logger.info("添加检测规则: {}", rule.getName());
        return this;
    }

    /**
     * 移除检测规则
     *
     * @param ruleId 规则 ID
     * @return 是否成功
     */
    public boolean removeRule(String ruleId) {
        return detectionRules.remove(ruleId) != null;
    }

    /**
     * 添加威胁情报
     *
     * @param intelligence 威胁情报
     * @return 当前检测器
     */
    public ThreatDetector addIntelligence(ThreatIntelligence intelligence) {
        threatIntelligence.put(intelligence.getIndicator(), intelligence);
        logger.info("添加威胁情报: {} - {}", intelligence.getType(), intelligence.getIndicator());
        return this;
    }

    /**
     * 检测威胁
     *
     * @param activity 活动日志
     * @return 威胁报告列表
     */
    public List<ThreatReport> detectThreat(ActivityLog activity) {
        List<ThreatReport> reports = new ArrayList<>();

        if (!config.isEnabled()) {
            return reports;
        }

        activityLogs.add(activity);
        if (activityLogs.size() > 1000) {
            activityLogs.remove(0);
        }

        for (DetectionRule rule : detectionRules.values()) {
            if (!rule.isEnabled()) {
                continue;
            }

            if (matchesRule(rule, activity)) {
                ThreatReport report = createReport(activity, rule);
                reports.add(report);

                threatCounters.get(rule.getThreatType()).increment();
                threatReports.add(report);

                logger.warn("威胁检测: {} - {} (评分: {})",
                        rule.getThreatType().getDisplayName(),
                        rule.getName(),
                        rule.getThreshold());
            }
        }

        if (config.isEnableThreatIntelligence()) {
            List<ThreatReport> intelReports = checkThreatIntelligence(activity);
            reports.addAll(intelReports);
        }

        return reports;
    }

    /**
     * 检测威胁（简化版本，返回单个报告或空）
     *
     * @param activity 活动日志
     * @return 威胁报告（如果有）
     */
    public Optional<ThreatReport> detectThreatSingle(ActivityLog activity) {
        List<ThreatReport> reports = detectThreat(activity);
        if (reports.isEmpty()) {
            return Optional.empty();
        }

        return reports.stream()
                .max(Comparator.comparingDouble(ThreatReport::getScore));
    }

    /**
     * 检查威胁情报
     */
    private List<ThreatReport> checkThreatIntelligence(ActivityLog activity) {
        List<ThreatReport> reports = new ArrayList<>();

        String ip = activity.getIpAddress();
        if (ip != null && threatIntelligence.containsKey(ip)) {
            ThreatIntelligence intel = threatIntelligence.get(ip);
            ThreatReport report = new ThreatReport(
                    activity.getSource(),
                    intel.getType(),
                    intel.getSeverity(),
                    "威胁情报匹配: " + intel.getDescription(),
                    intel.getSeverity().getLevel() * 0.25
            );
            report.addEvidence("matched_indicator", ip);
            reports.add(report);
        }

        return reports;
    }

    /**
     * 匹配检测规则
     */
    private boolean matchesRule(DetectionRule rule, ActivityLog activity) {
        String condition = rule.getCondition();

        if (condition.contains("failed_login_count")) {
            int count = getFailedLoginCount(activity.getSource());
            return count > rule.getThreshold() * 10;
        }

        if (condition.contains("contains_sql_injection")) {
            String details = activity.getDetails().toString();
            return containsSqlInjectionPattern(details);
        }

        if (condition.contains("contains_xss_pattern")) {
            String details = activity.getDetails().toString();
            return containsXssPattern(details);
        }

        if (condition.contains("unusual_access_pattern")) {
            return isUnusualAccessPattern(activity);
        }

        if (condition.contains("suspicious_behavior")) {
            return isSuspiciousActivity(activity);
        }

        return false;
    }

    /**
     * 获取失败登录次数
     */
    private int getFailedLoginCount(String source) {
        Instant windowStart = Instant.now().minus(java.time.Duration.ofMinutes(config.getWindowSizeMinutes()));

        return (int) activityLogs.stream()
                .filter(log -> log.getSource().equals(source))
                .filter(log -> log.getAction().equals("LOGIN_FAILED"))
                .filter(log -> log.getTimestamp().isAfter(windowStart))
                .count();
    }

    /**
     * 检查 SQL 注入模式
     */
    private boolean containsSqlInjectionPattern(String input) {
        if (input == null) return false;

        String[] patterns = {"'", "\"", ";", "--", "/*", "*/", "xp_", "sp_", "exec", "execute"};
        String lowerInput = input.toLowerCase();

        for (String pattern : patterns) {
            if (lowerInput.contains(pattern)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查 XSS 模式
     */
    private boolean containsXssPattern(String input) {
        if (input == null) return false;

        String[] patterns = {"<script", "javascript:", "onerror=", "onload=", "<iframe"};
        String lowerInput = input.toLowerCase();

        for (String pattern : patterns) {
            if (lowerInput.contains(pattern)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 检查异常访问模式
     */
    private boolean isUnusualAccessPattern(ActivityLog activity) {
        Instant windowStart = Instant.now().minus(java.time.Duration.ofMinutes(config.getWindowSizeMinutes()));

        long accessCount = activityLogs.stream()
                .filter(log -> log.getSource().equals(activity.getSource()))
                .filter(log -> log.getTimestamp().isAfter(windowStart))
                .count();

        return accessCount > 100;
    }

    /**
     * 检查可疑活动
     */
    private boolean isSuspiciousActivity(ActivityLog activity) {
        String action = activity.getAction();
        return action != null && (
                action.contains("ADMIN") ||
                action.contains("ROOT") ||
                action.contains("DELETE_ALL") ||
                action.contains("DROP")
        );
    }

    /**
     * 创建威胁报告
     */
    private ThreatReport createReport(ActivityLog activity, DetectionRule rule) {
        ThreatReport report = new ThreatReport(
                activity.getSource(),
                rule.getThreatType(),
                rule.getSeverity(),
                rule.getName(),
                rule.getThreshold()
        );

        report.addEvidence("rule_id", rule.getRuleId());
        report.addEvidence("activity", activity.getAction());
        report.addEvidence("target", activity.getTarget());

        report.addRecommendedAction("审查活动日志");
        if (rule.getSeverity().getLevel() >= ThreatLevel.HIGH.getLevel()) {
            report.addRecommendedAction("阻止来源 IP");
            report.addRecommendedAction("通知安全团队");
        }

        return report;
    }

    /**
     * 速率限制检查
     *
     * @param identifier 标识符
     * @return 是否允许
     */
    public boolean checkRateLimit(String identifier) {
        RateLimiter limiter = rateLimiters.computeIfAbsent(identifier,
                k -> new RateLimiter(config.getRateLimitThreshold(),
                        config.getWindowSizeMinutes() * 60 * 1000L));

        return limiter.isAllowed();
    }

    /**
     * 获取威胁统计
     *
     * @return 统计映射
     */
    public Map<ThreatType, Integer> getThreatStatistics() {
        Map<ThreatType, Integer> stats = new HashMap<>();
        threatCounters.forEach((type, counter) -> stats.put(type, counter.get()));
        return stats;
    }

    /**
     * 获取威胁报告历史
     *
     * @param limit 限制数量
     * @return 报告列表
     */
    public List<ThreatReport> getThreatReports(int limit) {
        int size = threatReports.size();
        int fromIndex = Math.max(0, size - limit);
        return new ArrayList<>(threatReports.subList(fromIndex, size));
    }

    /**
     * 设置配置
     */
    public ThreatDetector setConfig(DetectorConfig config) {
        this.config = config;
        return this;
    }

    /**
     * 获取配置
     */
    public DetectorConfig getConfig() {
        return config;
    }

    /**
     * 获取活跃威胁数量
     */
    public int getActiveThreatCount() {
        return threatReports.size();
    }

    /**
     * 获取检测规则数量
     */
    public int getRuleCount() {
        return detectionRules.size();
    }

    // Getters

    public boolean isEnabled() {
        return config.isEnabled();
    }

    public double getMinThreatScore() {
        return config.getMinThreatScore();
    }

    public int getWindowSizeMinutes() {
        return config.getWindowSizeMinutes();
    }

    public int getRateLimitThreshold() {
        return config.getRateLimitThreshold();
    }
}
