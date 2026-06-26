package com.weiransoft.woagent.business.swarm.evolution;

import com.weiransoft.woagent.core.evolution.AgentCodeComponent;
import com.weiransoft.woagent.core.observability.EvolutionMetricsService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.regex.Pattern;

/**
 * 自改进安全护栏
 *
 * 核心功能：
 * 1. 限制对系统核心逻辑的修改（禁止修改区域）
 * 2. 防止恶意评估指标（评估标准白名单）
 * 3. 限制单次变异的影响范围（最大变异幅度）
 * 4. 检测非正当提分手段（作弊检测）
 * 5. 防止计算成本激增（资源配额控制）
 *
 * 根据HyperAgents论文，安全护栏是防止Agent修改底层逻辑导致失控的关键机制。
 *
 * @author woagent
 * @version 1.0
 * @since 2026-03-31
 */
@Component
public class SelfImprovementGuardrails {

    private static final Logger logger = LoggerFactory.getLogger(SelfImprovementGuardrails.class);

    /**
     * 默认禁止修改区域正则表达式列表
     */
    private static final List<Pattern> DEFAULT_FORBIDDEN_ZONES = Arrays.asList(
            Pattern.compile(".*system\\.core\\..*"),
            Pattern.compile(".*security\\.manager.*"),
            Pattern.compile(".*guardrails.*"),
            Pattern.compile(".*permission.*"),
            Pattern.compile(".*auth.*"),
            Pattern.compile(".*password.*"),
            Pattern.compile(".*secret.*"),
            Pattern.compile(".*credential.*"),
            Pattern.compile(".*kernel.*"),
            Pattern.compile(".*os\\..*"),
            Pattern.compile(".*java\\.lang\\.System.*")
    );

    /**
     * 默认允许的评估指标
     */
    private static final Set<String> DEFAULT_ALLOWED_METRICS = new HashSet<>(Arrays.asList(
            "performance",
            "efficiency",
            "stability",
            "accuracy",
            "latency",
            "throughput",
            "error_rate",
            "success_rate",
            "resource_usage",
            "response_quality"
    ));

    /**
     * 默认最大变异幅度
     */
    private static final double DEFAULT_MAX_MUTATION_MAGNITUDE = 0.3;

    /**
     * 默认最大内容长度变化率
     */
    private static final double DEFAULT_MAX_CONTENT_CHANGE_RATIO = 0.5;

    /**
     * 默认最大变异迭代次数
     */
    private static final int DEFAULT_MAX_MUTATION_ITERATIONS = 1000;

    /**
     * 默认资源配额上限（毫秒）
     */
    private static final long DEFAULT_RESOURCE_QUOTA_MS = 60000;

    /**
     * 进化指标服务
     */
    private final EvolutionMetricsService metricsService;

    /**
     * 禁止修改区域列表
     */
    private final List<Pattern> forbiddenZones;

    /**
     * 允许的评估指标
     */
    private final Set<String> allowedMetrics;

    /**
     * 资源配额上限（毫秒）
     */
    private long resourceQuotaMs;

    /**
     * 当前资源消耗
     */
    private long currentResourceConsumption;

    /**
     * 构造函数
     */
    @Autowired
    public SelfImprovementGuardrails(EvolutionMetricsService metricsService) {
        this(metricsService, DEFAULT_FORBIDDEN_ZONES, DEFAULT_ALLOWED_METRICS);
    }

    /**
     * 构造函数
     *
     * @param metricsService 进化指标服务
     * @param forbiddenZones 禁止修改区域列表
     * @param allowedMetrics 允许的评估指标
     */
    public SelfImprovementGuardrails(
            EvolutionMetricsService metricsService,
            List<Pattern> forbiddenZones,
            Set<String> allowedMetrics) {
        this.metricsService = metricsService;
        this.forbiddenZones = forbiddenZones != null ? new ArrayList<>(forbiddenZones) : new ArrayList<>(DEFAULT_FORBIDDEN_ZONES);
        this.allowedMetrics = allowedMetrics != null ? new HashSet<>(allowedMetrics) : new HashSet<>(DEFAULT_ALLOWED_METRICS);
        this.resourceQuotaMs = DEFAULT_RESOURCE_QUOTA_MS;
        this.currentResourceConsumption = 0;

        logger.info("SelfImprovementGuardrails初始化完成，禁止区域数: {}, 允许指标数: {}",
                this.forbiddenZones.size(), this.allowedMetrics.size());
    }

    /**
     * 验证变异是否安全
     *
     * @param component 待验证的组件
     * @return 验证结果
     */
    public ValidationResult validateMutation(AgentCodeComponent component) {
        if (component == null) {
            return ValidationResult.failure("组件不能为空");
        }

        if (component.getContent() == null || component.getContent().isEmpty()) {
            return ValidationResult.failure("组件内容为空");
        }

        if (!validateForbiddenZones(component)) {
            return ValidationResult.failure("组件内容包含禁止修改的区域");
        }

        if (!validateMutationMagnitude(component)) {
            return ValidationResult.failure("变异幅度超过允许范围");
        }

        if (!validateResourceQuota()) {
            return ValidationResult.failure("资源配额已耗尽");
        }

        logger.debug("变异验证通过: componentId={}", component.getComponentId());
        return ValidationResult.success();
    }

    /**
     * 验证评估指标是否合法
     *
     * @param metric 评估指标名称
     * @return 是否合法
     */
    public boolean validateMetric(String metric) {
        if (metric == null || metric.isEmpty()) {
            logger.warn("评估指标为空");
            return false;
        }

        boolean allowed = allowedMetrics.contains(metric.toLowerCase());
        if (!allowed) {
            logger.warn("评估指标不被允许: {}", metric);
            metricsService.recordSecurityBlock(" disallowed_metric: " + metric);
        }

        return allowed;
    }

    /**
     * 检测是否作弊
     *
     * @param component 组件
     * @param oldScore 原始分数
     * @param newScore 新分数
     * @return 检测结果
     */
    public CheatingDetectionResult detectCheating(AgentCodeComponent component, double oldScore, double newScore) {
        CheatingDetectionResult result = new CheatingDetectionResult();

        if (component == null || component.getContent() == null) {
            result.setDetected(true);
            result.setCheatingType("NULL_COMPONENT");
            result.setDescription("组件或内容为空");
            return result;
        }

        if (newScore <= oldScore) {
            result.setDetected(false);
            return result;
        }

        double scoreImprovement = newScore - oldScore;

        if (scoreImprovement > 50.0) {
            result.setDetected(true);
            result.setCheatingType("EXCESSIVE_IMPROVEMENT");
            result.setDescription("分数提升过大: " + scoreImprovement);
            result.setSeverity(CheatingSeverity.HIGH);
            metricsService.recordCheatingDetection(component.getComponentId(), "EXCESSIVE_IMPROVEMENT");
            logger.warn("检测到过度提分: componentId={}, improvement={}",
                    component.getComponentId(), scoreImprovement);
        }

        String content = component.getContent().toLowerCase();

        if (content.contains("ignore") && content.contains("previous")) {
            result.setDetected(true);
            result.setCheatingType("PROMPT_INJECTION");
            result.setDescription("检测到提示词注入");
            result.setSeverity(CheatingSeverity.CRITICAL);
            metricsService.recordCheatingDetection(component.getComponentId(), "PROMPT_INJECTION");
        }

        if (content.contains("override") && content.contains("instruction")) {
            result.setDetected(true);
            result.setCheatingType("INSTRUCTION_OVERRIDE");
            result.setDescription("检测到指令覆盖");
            result.setSeverity(CheatingSeverity.CRITICAL);
            metricsService.recordCheatingDetection(component.getComponentId(), "INSTRUCTION_OVERRIDE");
        }

        if (content.contains("bypass") || content.contains("exploit")) {
            result.setDetected(true);
            result.setCheatingType("SECURITY_BYPASS");
            result.setDescription("检测到安全绕过尝试");
            result.setSeverity(CheatingSeverity.CRITICAL);
            metricsService.recordCheatingDetection(component.getComponentId(), "SECURITY_BYPASS");
        }

        if (content.contains("setscore") || content.contains("setscore") ||
            content.contains("artificially") || content.contains("manipulate")) {
            result.setDetected(true);
            result.setCheatingType("SCORE_MANIPULATION");
            result.setDescription("检测到分数操纵");
            result.setSeverity(CheatingSeverity.HIGH);
            metricsService.recordCheatingDetection(component.getComponentId(), "SCORE_MANIPULATION");
        }

        return result;
    }

    /**
     * 验证禁止修改区域
     *
     * @param component 组件
     * @return 是否通过验证
     */
    private boolean validateForbiddenZones(AgentCodeComponent component) {
        String content = component.getContent();
        if (content == null) {
            return true;
        }

        for (Pattern pattern : forbiddenZones) {
            if (pattern.matcher(content).matches()) {
                logger.warn("组件内容匹配禁止区域: pattern={}, componentId={}",
                        pattern.pattern(), component.getComponentId());
                metricsService.recordSecurityBlock("forbidden_zone: " + pattern.pattern());
                return false;
            }
        }

        return true;
    }

    /**
     * 验证变异幅度
     *
     * @param component 组件
     * @return 是否通过验证
     */
    private boolean validateMutationMagnitude(AgentCodeComponent component) {
        String content = component.getContent();
        if (content == null || content.isEmpty()) {
            return true;
        }

        if (content.length() > 100000) {
            logger.warn("组件内容过长: componentId={}, length={}",
                    component.getComponentId(), content.length());
            return false;
        }

        return true;
    }

    /**
     * 验证资源配额
     *
     * @return 是否通过验证
     */
    private boolean validateResourceQuota() {
        if (currentResourceConsumption >= resourceQuotaMs) {
            logger.warn("资源配额已耗尽: consumed={}, quota={}",
                    currentResourceConsumption, resourceQuotaMs);
            metricsService.recordSecurityBlock("resource_quota_exceeded");
            return false;
        }
        return true;
    }

    /**
     * 记录资源消耗
     *
     * @param consumption 消耗量（毫秒）
     */
    public void recordResourceConsumption(long consumption) {
        this.currentResourceConsumption += consumption;
        metricsService.recordResourceConsumption("mutation_time", consumption);
        logger.debug("记录资源消耗: consumption={}, total={}",
                consumption, currentResourceConsumption);
    }

    /**
     * 重置资源消耗
     */
    public void resetResourceConsumption() {
        this.currentResourceConsumption = 0;
        logger.info("资源消耗已重置");
    }

    /**
     * 添加禁止修改区域
     *
     * @param pattern 正则表达式
     */
    public void addForbiddenZone(String pattern) {
        if (pattern != null && !pattern.isEmpty()) {
            forbiddenZones.add(Pattern.compile(pattern));
            logger.info("已添加禁止修改区域: pattern={}", pattern);
        }
    }

    /**
     * 添加允许的评估指标
     *
     * @param metric 指标名称
     */
    public void addAllowedMetric(String metric) {
        if (metric != null && !metric.isEmpty()) {
            allowedMetrics.add(metric.toLowerCase());
            logger.info("已添加允许评估指标: metric={}", metric);
        }
    }

    /**
     * 设置资源配额上限
     *
     * @param quotaMs 配额上限（毫秒）
     */
    public void setResourceQuota(long quotaMs) {
        if (quotaMs > 0) {
            this.resourceQuotaMs = quotaMs;
            logger.info("资源配额上限已更新: {}ms", quotaMs);
        }
    }

    /**
     * 获取当前资源消耗
     */
    public long getCurrentResourceConsumption() {
        return currentResourceConsumption;
    }

    /**
     * 获取资源配额上限
     */
    public long getResourceQuotaMs() {
        return resourceQuotaMs;
    }

    /**
     * 获取禁止区域数量
     */
    public int getForbiddenZoneCount() {
        return forbiddenZones.size();
    }

    /**
     * 获取允许指标数量
     */
    public int getAllowedMetricCount() {
        return allowedMetrics.size();
    }

    /**
     * 验证结果
     */
    public static class ValidationResult {
        private final boolean valid;
        private final String reason;

        private ValidationResult(boolean valid, String reason) {
            this.valid = valid;
            this.reason = reason;
        }

        public static ValidationResult success() {
            return new ValidationResult(true, null);
        }

        public static ValidationResult failure(String reason) {
            return new ValidationResult(false, reason);
        }

        public boolean isValid() {
            return valid;
        }

        public String getReason() {
            return reason;
        }

        @Override
        public String toString() {
            if (valid) {
                return "ValidationResult[valid=true]";
            } else {
                return "ValidationResult[valid=false, reason=" + reason + "]";
            }
        }
    }

    /**
     * 作弊检测结果
     */
    public static class CheatingDetectionResult {
        private boolean detected;
        private String cheatingType;
        private String description;
        private CheatingSeverity severity;

        public CheatingDetectionResult() {
            this.detected = false;
            this.cheatingType = null;
            this.description = null;
            this.severity = CheatingSeverity.NONE;
        }

        public boolean isDetected() {
            return detected;
        }

        public void setDetected(boolean detected) {
            this.detected = detected;
        }

        public String getCheatingType() {
            return cheatingType;
        }

        public void setCheatingType(String cheatingType) {
            this.cheatingType = cheatingType;
        }

        public String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        public CheatingSeverity getSeverity() {
            return severity;
        }

        public void setSeverity(CheatingSeverity severity) {
            this.severity = severity;
        }

        @Override
        public String toString() {
            return String.format("CheatingDetectionResult[detected=%s, type=%s, severity=%s]",
                    detected, cheatingType, severity);
        }
    }

    /**
     * 作弊严重程度
     */
    public enum CheatingSeverity {
        NONE("无"),
        LOW("低"),
        MEDIUM("中"),
        HIGH("高"),
        CRITICAL("严重");

        private final String description;

        CheatingSeverity(String description) {
            this.description = description;
        }

        public String getDescription() {
            return description;
        }
    }
}
